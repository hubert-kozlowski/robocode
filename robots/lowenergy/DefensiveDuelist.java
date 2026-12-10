package lowenergy;

import java.awt.Color;

import robocode.BulletHitEvent;
import robocode.HitByBulletEvent;
import robocode.HitRobotEvent;
import robocode.HitWallEvent;
import robocode.Robot;
import robocode.Rules;
import robocode.ScannedRobotEvent;

/**
 * A Robot-only duelist that prioritizes surviving over high-volume firing.
 *
 * <p>Unlike an {@code AdvancedRobot}, {@link Robot} has blocking movement and
 * turn calls. This robot deliberately uses a small number of complete actions:
 * a radar sweep finds an opponent, the scan event aims and fires, then it moves
 * to a wall-safe point roughly perpendicular to that opponent.</p>
 */
public class DefensiveDuelist extends Robot {
    private static final double WALL_MARGIN = 80;
    private static final double WALL_LOOK_AHEAD = 120;
    private static final double MOVE_DISTANCE = 110;
    private static final double MIN_FIRE_POWER = 0.5;
    private static final double ENERGY_RESERVE = 12;

    private int orbitDirection = 1;
    private double previousEnemyEnergy = Double.NaN;
    private double knownEnemyEnergyChange;

    @Override
    public void run() {
        setBodyColor(new Color(34, 84, 61));
        setGunColor(new Color(39, 50, 56));
        setRadarColor(new Color(185, 211, 196));
        setBulletColor(new Color(240, 213, 120));
        setScanColor(new Color(185, 211, 196));

        // A full sweep is blocking on Robot, so scan events remain the control loop.
        while (true) {
            turnRadarRight(360);
        }
    }

    @Override
    public void onScannedRobot(ScannedRobotEvent event) {
        if (enemyLikelyFired(event.getEnergy())) {
            // Change lateral direction at the likely firing time, not at a fixed rhythm.
            orbitDirection *= -1;
        }

        double firePower = chooseFirePower(event.getDistance(), event.getEnergy());
        aimAndFire(event, firePower);
        movePerpendicularTo(event);
    }

    /**
     * Detects a plausible enemy shot while removing energy changes reported by
     * local events. An enemy's valid bullet power is strictly within 0.1..3.0.
     */
    private boolean enemyLikelyFired(double enemyEnergy) {
        boolean fired = false;
        if (!Double.isNaN(previousEnemyEnergy)) {
            double drop = previousEnemyEnergy - enemyEnergy + knownEnemyEnergyChange;
            fired = drop >= 0.1 && drop <= 3.0;
        }
        previousEnemyEnergy = enemyEnergy;
        knownEnemyEnergyChange = 0;
        return fired;
    }

    /**
     * Keeps long-range shots inexpensive and preserves a reserve for movement
     * mistakes, collisions, and late-round targeting opportunities.
     */
    private double chooseFirePower(double distance, double enemyEnergy) {
        if (getEnergy() <= ENERGY_RESERVE + MIN_FIRE_POWER) {
            return 0;
        }

        double power;
        if (distance > 500) {
            power = 0.6;
        } else if (distance > 300) {
            power = 0.9;
        } else if (distance > 150) {
            power = 1.2;
        } else {
            power = 1.6;
        }

        // Do not spend a large bullet on an opponent that needs only a small hit.
        power = Math.min(power, Math.max(MIN_FIRE_POWER, enemyEnergy / 4.0));
        return Math.min(power, getEnergy() - ENERGY_RESERVE);
    }

    /** A simple linear lead is reliable against constant-velocity opponents. */
    private void aimAndFire(ScannedRobotEvent event, double power) {
        if (power == 0) {
            return;
        }

        double absoluteBearing = getHeading() + event.getBearing();
        double enemyX = getX() + Math.sin(Math.toRadians(absoluteBearing)) * event.getDistance();
        double enemyY = getY() + Math.cos(Math.toRadians(absoluteBearing)) * event.getDistance();
        double bulletSpeed = Rules.getBulletSpeed(power);
        double travelTime = event.getDistance() / bulletSpeed;

        // Project once, then clamp: a lead outside the field is never a useful aim point.
        enemyX += Math.sin(Math.toRadians(event.getHeading())) * event.getVelocity() * travelTime;
        enemyY += Math.cos(Math.toRadians(event.getHeading())) * event.getVelocity() * travelTime;
        enemyX = clamp(enemyX, WALL_MARGIN, getBattleFieldWidth() - WALL_MARGIN);
        enemyY = clamp(enemyY, WALL_MARGIN, getBattleFieldHeight() - WALL_MARGIN);

        double aim = Math.toDegrees(Math.atan2(enemyX - getX(), enemyY - getY()));
        turnGunRight(normalizeRelativeAngle(aim - getGunHeading()));
        if (getGunHeat() == 0 && getEnergy() > ENERGY_RESERVE + power) {
            fire(power);
        }
    }

    /**
     * Orbits at a safe, perpendicular angle. If that direction would cross the
     * safety margin, it is progressively bent toward the enemy until it fits.
     */
    private void movePerpendicularTo(ScannedRobotEvent event) {
        double absoluteBearing = getHeading() + event.getBearing();
        double desiredHeading = absoluteBearing - 90 * orbitDirection;
        int attempts = 0;
        while (!isSafeAhead(desiredHeading) && attempts++ < 45) {
            desiredHeading += 8 * orbitDirection;
        }

        double turn = normalizeRelativeAngle(desiredHeading - getHeading());
        if (Math.abs(turn) > 90) {
            turn = normalizeRelativeAngle(turn + 180);
            turnRight(turn);
            ahead(-MOVE_DISTANCE);
        } else {
            turnRight(turn);
            ahead(MOVE_DISTANCE);
        }
    }

    private boolean isSafeAhead(double heading) {
        double projectedX = getX() + Math.sin(Math.toRadians(heading)) * WALL_LOOK_AHEAD;
        double projectedY = getY() + Math.cos(Math.toRadians(heading)) * WALL_LOOK_AHEAD;
        return projectedX >= WALL_MARGIN && projectedX <= getBattleFieldWidth() - WALL_MARGIN
                && projectedY >= WALL_MARGIN && projectedY <= getBattleFieldHeight() - WALL_MARGIN;
    }

    @Override
    public void onBulletHit(BulletHitEvent event) {
        knownEnemyEnergyChange -= Rules.getBulletDamage(event.getBullet().getPower());
    }

    @Override
    public void onHitByBullet(HitByBulletEvent event) {
        knownEnemyEnergyChange += Rules.getBulletHitBonus(event.getBullet().getPower());
        orbitDirection *= -1;
    }

    @Override
    public void onHitWall(HitWallEvent event) {
        orbitDirection *= -1;
    }

    @Override
    public void onHitRobot(HitRobotEvent event) {
        knownEnemyEnergyChange -= 0.6;
        orbitDirection *= -1;
        if (Math.abs(event.getBearing()) < 90) {
            back(80);
        } else {
            ahead(80);
        }
    }

    private static double normalizeRelativeAngle(double angle) {
        while (angle > 180) {
            angle -= 360;
        }
        while (angle <= -180) {
            angle += 360;
        }
        return angle;
    }

    private static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(value, maximum));
    }
}
