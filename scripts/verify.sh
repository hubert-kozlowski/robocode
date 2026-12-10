#!/usr/bin/env sh
set -eu

robot=robots/lowenergy/DefensiveDuelist.java

grep -q 'extends Robot' "$robot"
! grep -Eq 'extends (AdvancedRobot|AdvancedRadiansRobot)' "$robot"
! grep -q 'import robocode.AdvancedRobot' "$robot"
grep -q 'enemyLikelyFired' "$robot"
grep -q 'isSafeAhead' "$robot"
grep -q 'chooseFirePower' "$robot"

output_dir=$(mktemp -d)
trap 'rm -rf "$output_dir"' EXIT

if [ -n "${ROBOCODE_JAR:-}" ]; then
  javac -cp "$ROBOCODE_JAR" -d "$output_dir" "$robot"
  echo "Robot-only contract and Robocode API compilation checks passed."
  exit 0
fi

# Compile against the exact, minimal surface used by this source. This catches
# Java syntax and method-signature mistakes when Robocode is not installed.
mkdir -p "$output_dir/robocode"
cat > "$output_dir/robocode/Robot.java" <<'JAVA'
package robocode;
import java.awt.Color;
public class Robot {
  public void run() {} public void onScannedRobot(ScannedRobotEvent e) {}
  public void onBulletHit(BulletHitEvent e) {} public void onHitByBullet(HitByBulletEvent e) {}
  public void onHitRobot(HitRobotEvent e) {} public void onHitWall(HitWallEvent e) {}
  public void setBodyColor(Color c) {} public void setGunColor(Color c) {}
  public void setRadarColor(Color c) {} public void setBulletColor(Color c) {}
  public void setScanColor(Color c) {} public void turnRadarRight(double d) {}
  public void turnGunRight(double d) {} public void turnRight(double d) {}
  public void ahead(double d) {} public void back(double d) {} public void fire(double p) {}
  public double getHeading() { return 0; } public double getGunHeading() { return 0; }
  public double getGunHeat() { return 0; } public double getEnergy() { return 0; }
  public double getX() { return 0; } public double getY() { return 0; }
  public double getBattleFieldWidth() { return 0; } public double getBattleFieldHeight() { return 0; }
}
JAVA
cat > "$output_dir/robocode/ScannedRobotEvent.java" <<'JAVA'
package robocode;
public class ScannedRobotEvent {
  public double getEnergy() { return 0; } public double getDistance() { return 0; }
  public double getBearing() { return 0; } public double getHeading() { return 0; }
  public double getVelocity() { return 0; }
}
JAVA
cat > "$output_dir/robocode/Bullet.java" <<'JAVA'
package robocode; public class Bullet { public double getPower() { return 0; } }
JAVA
cat > "$output_dir/robocode/BulletHitEvent.java" <<'JAVA'
package robocode; public class BulletHitEvent { public Bullet getBullet() { return null; } }
JAVA
cat > "$output_dir/robocode/HitByBulletEvent.java" <<'JAVA'
package robocode; public class HitByBulletEvent { public Bullet getBullet() { return null; } }
JAVA
cat > "$output_dir/robocode/HitRobotEvent.java" <<'JAVA'
package robocode; public class HitRobotEvent { public double getBearing() { return 0; } }
JAVA
cat > "$output_dir/robocode/HitWallEvent.java" <<'JAVA'
package robocode; public class HitWallEvent {}
JAVA
cat > "$output_dir/robocode/Rules.java" <<'JAVA'
package robocode;
public final class Rules {
  public static double getBulletSpeed(double p) { return 0; }
  public static double getBulletDamage(double p) { return 0; }
  public static double getBulletHitBonus(double p) { return 0; }
}
JAVA
javac -d "$output_dir/classes" "$output_dir"/robocode/*.java "$robot"
echo "Robot-only contract and Java syntax checks passed (set ROBOCODE_JAR for API compilation)."
