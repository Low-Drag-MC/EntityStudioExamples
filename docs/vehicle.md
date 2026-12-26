[All examples](../README.md)

# The sports car

![](images/vehicle.jpg)

A rear-wheel-drive car with five gears, made the way a mod would make one on EntityStudio: everything car-shaped is in
this mod, and EntityStudio is used only through what any mod can reach.

## Try it

1. Put a car down in front of you, either of the two:

   ```
   /es spawn es_examples_vehicle:sports_car
   /es spawn es_examples_vehicle:sports_car_physics
   ```

2. Wear the driver, the player's half of driving: the key to get in and out, the hands on the wheel and the dashboard.

   ```
   /es mount @s driver es_examples_vehicle:driver
   ```

   The hands need the built-in player on your body, which a new player wears already; otherwise
   `/es mount @s body es:player` first.

3. Walk up to the car and press **G**.

| Key | |
| --- | --- |
| W / S | Throttle / brake, and reverse from a stop |
| A / D | Steer |
| Space | Handbrake: pulled in a turn at speed, the rear slides, smokes and leaves marks |
| Ctrl | Nitro while the throttle is down, for two and a half seconds; it fills up again by itself, the bar on the dashboard shows how far |
| H | Headlights |
| R | Back on its wheels, facing the same way; a car left on its roof or side is put back by itself after a few seconds |
| G | Get in (the driver's seat if it is free, else the next free one) or out; sneaking gets out too |
| F5 | Behind the car, or inside it with your hands on the wheel |

Things to try: drive up half a block (a whole block is a wall); run into a pig fast, and at a crawl; drive at night
with the lights on; burn the nitro down a long straight; scrape along a stone wall and along a wooden one; sit a second
player in the passenger seat.

## The two prefabs

They differ in one setting, the movement's backend. Both are the same car on the same springs and tyres, and both lean
into turns and under braking; what differs is what moves the body:

Its body's shape is three box colliders under a rigid body at the prefab's root, which you can see and change in the
editor; both cars collide with them and are weighed by them.

- `sports_car` works its body out in the movement and sweeps those boxes against the blocks itself, as a mob does. Its
  rigid body goes along with it in the physics world, so physics objects bump off it and players cannot walk into it.
- `sports_car_physics` hands its rigid body to the physics world, pushed by its wheels: it also pushes and is pushed by
  physics objects.

## Where things are

The code is in `com.lowdragmc.esexamples.vehicle`, the files in `assets/es_examples_vehicle/`.

| | |
| --- | --- |
| `VehicleExample` | What the car registers, and where it starts |
| `VehicleMovementComponent` | The car's movement: engine, gearbox, differential, steering, wheels, suspension and tyres, run by the server and predicted by the driver |
| `sim/` | The car itself as plain Java, tested without a game |
| `VehiclePhysicsTarget`, `VehicleBody`, `VehicleSweep` | The physics backend's hold on the car's rigid body, how the car is weighed by it, and the other car's sweep of its boxes |
| `anim/WheelControllerNode` | An animation node of the mod's own: each wheel turned, steered and dropped as the movement has it |
| `riding/` | Seats (who sits where, who drives, where they get out), the doors, and the driver the player wears |
| `*Component` | Input, lights, engine sound, tyre smoke and marks, the nitro's flames, sound and speed blur, sparks along walls, hitting creatures, getting back on its wheels |
| `client/` | The walk up to a door, and the wheel node's look in the editor |
| `dev/` | The code that made the car's files: the import, the blueprints, the effects, the prefabs. Not in the jar |
| `test/` | Its GameTests, and the tests with a server and two clients |
| `tools/vehicle/` | The Blender script that made the model, and the scripts that made the sounds |

## Credits

The car is made from [CarConcept](https://github.com/KhronosGroup/glTF-Sample-Assets/tree/main/Models/CarConcept)
by Eric Chadwick, © 2024 Darmstadt Graphics Group GmbH, licensed under
[CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Changed: rigged, fewer triangles, logos removed, materials
made plain PBR, door, hood and trunk animations added. The engine sound is synthesised by
`tools/vehicle/engine_sound.sh`, the nitro's sounds and the body's against a wall by `tools/vehicle/nitro_sounds.py`.
