[All examples](../README.md)

# The owl's shop

![](images/shop.jpg)

Hoot & Co. sells twelve things out of a hollow stump, and its keeper is an owl. You are sent there with a list, a purse that
is too small for it, and as much time as a candle takes to burn down. What the purse does not pay for you have to talk down,
or take while the owl looks elsewhere; it hears well, and it flies faster than you run.

## Try it

1. Go to a flat place with about 12 blocks free each way and put the shop down. It is built round you: you stand on its
   carpet, before the counter.

   ```
   /es spawn es_examples_shop:shop
   ```

2. Press the **using key** (right click) on the owl, or on the bell on its counter. Choose an errand:
   *Breakfast* is the kind one, *The Festival* is not.

3. Ask for something, at the counter or by the using key on the shelf. The owl fetches it, lays it on the counter and names
   its price.

| At the counter | |
| --- | --- |
| The slider | Think of a sum. Watch the owl's eyes meanwhile: they go wide at a sum it would take |
| Offer, Pay | Say the sum, or pay what is asked. Each offer wears its patience, and too low a one offends it |
| Praise | Its feathers, its shop or its wisdom: it is proud of one of them that day, and what it does when nobody asks for anything shows which |
| Look it over | Take the good in your hands: drag to turn it, and click on what is wrong with it. Not everything has something |
| Walk away | With a fair offer on the table it calls you back, once |

| In the shop | |
| --- | --- |
| Using key on a shelf | Ask for what stands there |
| Sneak, and hold the using key on it | Steal it. The eye on your screen says how much of it the owl has seen |
| Using key on its empty place | Put it back |

Out of the shop and away with it, it is yours. If the owl sees you with it, it comes after you and dives: leap aside three times
and it gives up. If you do not, you end in the trough before the door, ten coins poorer, and the third time you are thrown out.
An errand earns up to three stars: for the whole list, for never having been caught, and for money left in the purse.

Things to try: offer one coin; ring the bell on and on; creep in without touching the door's chime; stay away for a while and come
back quietly, for it naps when nobody is there; ask for something from the top shelf and use the time; let a second player keep it
busy while you help yourself.

## How it is made

- One entity with one component is the whole shop. The server knows the rules, where each good is and what the owl does, thinks
  and says; each client puts the owl and the goods up by itself, as prefabs only it has, and moves them smoothly from what it is
  told.
- The owl's mind is plain Java: a script of steps for what its body is at, and beside it senses that go on all the time. It
  looks at what it is busy with, so what it cannot see is what a player would think it cannot see.
- Its body is animated by clips and montages in an animation blueprint, and its face by the same blueprint bone by bone: lids,
  pupils, brows, tufts and beak follow its mood each frame. That it blows itself up in anger and goes thin in fright are morphs.
- It carries a player off by seating them on the shop, which is `Rideable`, at the place of its talons.
- The counter is a camera of its own with an interface over it: the goods are turned over in the world, not in the interface.
- The light in the shop is baked into the corners of the model, daylight and lamplight apart, and the shader graph weighs them by
  the time of day.

## Where things are

The code is in `com.lowdragmc.esexamples.ai_playground.shop`, the files in `assets/es_examples_shop/`.

| | |
| --- | --- |
| `ShopExample` | What the example registers, and where it starts |
| `ShopComponent` | The shop on the server and what clients are told of it: customers, goods, the candle, who is near and who is carried |
| `KeeperMind`, `Keeper`, `Script` | What the owl decides, its body, and what it does one thing after the other |
| `ShopRoom` | Every place in the shop |
| `ShopAct` | What a player asks of the server |
| `rules/` | Haggling, errands, suspicion and what an owl sees and hears, as plain Java, tested without a game |
| `client/ShopStage`, `Owl`, `Ware` | What is seen of it: the owl with its face, and the goods |
| `client/CounterScreen`, `ShopCamera` | The counter: interface and camera |
| `client/ShopHud`, `Bubble`, `ShopClient` | The list and the eye on the screen, what the owl says, and the keys |
| `dev/` | The code that made the files: the import, the shader graph, the effects, the prefabs. Not in the jar |
| `test/` | Its GameTests, and the test with a server and two clients |
| `tools/ai_playground/shop/` | The Blender scripts that model and light the shop and make the goods and the owl with its clips, and the scripts that make the pictures and sounds |

The models, textures, animations, effects, music and sounds are all made by those scripts, from nothing.
