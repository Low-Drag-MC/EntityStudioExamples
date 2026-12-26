[All examples](../README.md)

# Living chess

![](images/chess.jpg)

A stone court under a night sky, and on it a game of chess with every rule. The pieces are statues of two courts: they
march to their squares, leap, glide and stamp, and a capture is a fight, one kind for each piece. The game is played from
above, or on foot between the pieces.

## Try it

1. Go to a flat place, at night for the best of it, with about 30 blocks free each way, and put the board down:

   ```
   /es spawn es_examples_chess:board
   ```

2. Look at the board and press the **using key** (right click). Choose whom to play, your side and how strong the
   computer is, and press **Begin**.

3. Click a piece: the squares it can go to are lit, the ones where it would take something in red. Click one of them.

| From above | |
| --- | --- |
| Left button | Pick a piece, then its square; what the piece is and does is told below |
| Right button, dragged | Look round the board |
| Wheel | Nearer and farther |
| Take back | Your last move, and the computer's answer; playing both sides, one move at a time. Against a friend nothing is taken back |
| Offer draw, claim draw | A friend may accept; the computer does when it is losing. After three repetitions or fifty quiet moves it can be claimed |
| Duels: close / far | Whether the camera goes to each fight, or stays where it is |
| Walk, Esc | Down onto the board |

| On foot | |
| --- | --- |
| Using key | Pick the piece under the crosshair, then its square, from anywhere on the board |
| Sneak + using key | Back to the view from above |

Things to try: let every kind of piece take one; bring a pawn to the last row; castle; take en passant; choose *Watch* and
let two computers play while you walk among them; choose *A friend* and let a second player press the using key on the
board.

## How it is made

- The server knows a chess position and nothing else. The table component keeps the game, checks each move, lets the
  computer think on a thread of its own, saves the game with the prefab, and sends it to clients as one line of text.
- Each client puts the statues up by itself, as prefabs only it has, and *performs* what was played: a `Performance` is a
  timeline of walking, montages, effects, sounds and camera shots written for the move. A client that comes late sees the
  position as it stands.
- The six pieces have one prefab each, dressed for its court by material parameters: the glow in the seams, how far a
  statue is built up as it rises, and how it burns away when it is beaten are one shader graph.
- A broken statue is real: the model is cut into pieces beforehand, and they are thrown as rigid bodies.

## Where things are

The code is in `com.lowdragmc.esexamples.ai_playground.chess`, the files in `assets/es_examples_chess/`.

| | |
| --- | --- |
| `ChessExample` | What the example registers, and where it starts |
| `ChessTableComponent` | The game on the server: seats, moves, the computer, draws, taking back; and what clients are told |
| `ChessAct` | What a player asks of the server |
| `rules/` | Chess as plain Java, tested without a game: moves, notation, draws, and the computer that plays |
| `client/Stage`, `Performance`, `Timeline` | The statues on the board, and how each move is performed |
| `client/TableCamera` | The view from above, and the shots of the duels, which look for an angle no other piece stands in |
| `client/TableScreen` | The interface, in LDLib2's UI |
| `client/ChessClient`, `Hand` | Playing on foot, and picking pieces |
| `dev/` | The code that made the files: the import, the shader graph, the effects, the prefabs; and the films. Not in the jar |
| `test/` | Its GameTests, and the test with a server and two clients |
| `tools/ai_playground/chess/` | The Blender scripts that model, rig, animate and break the pieces and build the court, and the script that makes the sounds |

The models, textures, animations, effects and sounds are all made by those scripts, from nothing.
