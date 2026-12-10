# Defensive Duelist

A deliberately small Robocode duelist that **extends only `robocode.Robot`**. It does not use `AdvancedRobot`, asynchronous `set*` commands, custom events, or queued actions.

## Strategy

This is a defensive, energy-conscious baseline rather than a claim of top-tier RoboRumble performance. True wave surfing needs per-tick prediction and asynchronous control, which are a poor fit for the blocking action model of `Robot`. The bot implements the strongest practical subset for that constraint:

1. **Perpendicular orbiting:** after a scan it moves roughly 90° to the enemy rather than toward or away from it. This makes simple head-on targeting miss more often.
2. **Shot-timed direction changes:** enemy energy drops of 0.1–3.0 indicate a likely shot. The bot reverses its orbit only then, avoiding a predictable fixed movement cadence.
3. **Energy bookkeeping:** bullet-hit, hit-by-bullet, and collision events are included when interpreting an energy drop, reducing false shot detections.
4. **Wall-aware steering:** a 120-pixel look-ahead stays inside an 80-pixel safety margin. If the orbit would leave that rectangle, the heading is bent toward the enemy until it is safe. That avoids damaging wall impacts and the predictable stops they cause.
5. **Conservative linear targeting:** it leads a constant-velocity target once, clamps the predicted position to the field, and uses small shots at long range. Firepower is 0.6–1.6, with a 12-energy reserve; it is capped when the target has little energy left.

The bot spends no energy on a speculative shot when it is at or below its reserve. Movement itself does not cost Robocode energy, but this movement is designed to reduce expensive wall/robot collisions and incoming bullet damage.

## Why these choices

The implementation is based on established, documented techniques, adapted specifically to `Robot`'s blocking APIs:

- The [official `Robot` API](https://robocode.sourceforge.io/docs/robocode/robocode/Robot.html) documents that `ahead`, `turnRight`, and `fire` execute immediately, so the control loop uses radar sweeps and scan callbacks rather than `AdvancedRobot` patterns.
- [The Book of Robocode on energy-drop detection](https://book.robocode.dev/movement/advanced-evasion/dodging-bullets.html) explains that a 0.1–3.0 enemy energy decrease is a likely bullet and why local energy changes must be accounted for.
- [RoboWiki's wall smoothing implementations](https://robowiki.net/wiki/Wall_Smoothing/Implementations) show the standard safe-rectangle / iterative steering approach used here in a simpler degree-based form.
- [Robocode Lesson #5](http://mark.random-article.com/weber/java/robocode/lesson5.html) describes perpendicular movement and changing direction after wall or robot contact.

## Install and run

1. Install Robocode.
2. Copy the `robots/lowenergy` directory into Robocode's `robots` directory (or compile it there with the Robocode API on the classpath).
3. Start a one-on-one battle with `lowenergy.DefensiveDuelist`.

The source layout follows Robocode's package convention: the class is `lowenergy.DefensiveDuelist` at `robots/lowenergy/DefensiveDuelist.java`.

## Verification

Run:

```sh
./scripts/verify.sh
```

This always checks the source-only `Robot` contract and the required defensive/energy strategy pieces. To also compile it, provide the path to a local Robocode API JAR:

```sh
ROBOCODE_JAR=/path/to/robocode.jar ./scripts/verify.sh
```

No Robocode JAR is committed because it is an external runtime dependency.

## Deliberate limitations

- It is optimized for one-on-one battles. In melee, a single scan target is insufficient for robust movement.
- The one-pass linear lead is intentionally inexpensive, but a target that changes speed or direction frequently will reduce its hit rate.
- Enemy wall impacts remain an unavoidable source of occasional false energy-drop detections because `Robot` cannot observe the enemy's prior speed.
- The bot favors survivability and energy retention over maximum damage output; tune `ENERGY_RESERVE`, the distance bands, and wall margin only after measuring battles against the intended opponents.
