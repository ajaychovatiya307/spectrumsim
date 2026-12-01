# Auto-suggest: where should the next tower go?

The **Suggest tower** button answers one question: *which single tower, placed where, adds the most coverage for the money?* It works in two steps:

1. **Find the biggest dead zone.** Group neighbouring "no coverage" cells into areas with **BFS** (breadth-first search) and take the largest.
2. **Choose the best tower for it, greedily.** Try a few positions in and around that zone with every tower type, and keep the one with the **most newly covered area per rupee**.

Both steps work on the coverage grid from [coverage-concepts.md](coverage-concepts.md): every cell is STRONG, WEAK or NONE.

---

## 1. Finding connected dead zones with BFS

### The problem

The coverage grid has thousands of NONE cells, but they form a few *areas*. A tower placed in the middle of a large dead area helps far more than one placed in a corner with three dead cells. So first we need to know which NONE cells belong together.

Two dead cells belong to the same zone when you can walk from one to the other **through dead cells only**, moving up, down, left or right (four neighbours).

### Small example

A 6 × 6 grid. `#` = NONE (dead), `.` = covered:

```
      col 0 1 2 3 4 5
row 0     # # . . . .
row 1     # # . . # .
row 2     . . . . # #
row 3     . # . . # #
row 4     . . . . . .
row 5     # . . . . .
```

There are 11 dead cells, but they form **four** zones:

| Zone | Cells | Size |
|---|---|---|
| A | (0,0) (0,1) (1,0) (1,1) | 4 |
| B | (1,4) (2,4) (2,5) (3,4) (3,5) | 5 |
| C | (3,1) | 1 |
| D | (5,0) | 1 |

The largest is **B, with 5 cells**.

### How BFS finds a zone

BFS explores a zone like a drop of ink spreading: first the starting cell, then all its neighbours, then *their* neighbours, and so on. It uses a **queue** (first in, first out) and a **visited** marker, so no cell is handled twice.

```
for every cell in the grid:
    if the cell is dead and not visited yet:
        start a new zone
        put the cell in the queue, mark it visited
        while the queue is not empty:
            take the first cell out of the queue, add it to the zone
            for each of its 4 neighbours:
                if the neighbour is inside the grid, dead, and not visited:
                    mark it visited, put it in the queue
```

**Trace for zone B**, starting at (1,4):

| Step | Take out | Add to queue | Queue afterwards | Zone so far |
|---|---|---|---|---|
| 1 | (1,4) | (2,4) – the only dead neighbour | (2,4) | 1 cell |
| 2 | (2,4) | (3,4), (2,5) | (3,4) (2,5) | 2 cells |
| 3 | (3,4) | (3,5) | (2,5) (3,5) | 3 cells |
| 4 | (2,5) | – (3,5) is already visited | (3,5) | 4 cells |
| 5 | (3,5) | – | empty | **5 cells** |

**Why "visited" matters:** in step 4, (3,5) is a neighbour again. Without the marker it would be added twice and counted twice, and in a big zone the loop could run forever.

**Cost:** every cell enters the queue at most once and looks at 4 neighbours, so the work is about *4 × number of cells*. For 40 000 cells that takes well under a millisecond.

**Why a queue and not recursion:** a recursive flood fill on a 40 000-cell zone would nest 40 000 calls deep and crash with a `StackOverflowError`. A queue needs no extra call depth.

### Why only 4 neighbours, not 8?

Cells that touch only at a corner are counted as *different* zones:

```
# .
. #
```

These are two zones of 1 cell each. Diagonal contact is just a point, and a tower in "the middle" of that pair would stand on a covered cell. With 4-neighbour connectivity, a zone is always a solid area you can walk through.

### Where is the zone's centre?

The obvious answer is the **centroid**: the average latitude and longitude of all the zone's cells. For zone B that is the average of rows (1,2,2,3,3) = 2.2 and columns (4,4,5,4,5) = 4.4, close to cell (2,4), which is inside the zone.

But for a curved zone, the centroid can fall **outside** it. Think of a C-shaped dead zone wrapped around a covered town centre: its average point lies in the covered town. So the engine uses the **dead cell closest to the centroid** as the zone's centre. That cell is always inside the zone, and it is still "in the middle" for normal, compact zones.

### What the detector returns

For the largest zone: number of cells, area in km² (cells × cell area), the centre cell's latitude and longitude, and the zone's bounding box (south, west, north, east). Ties in size are broken by which zone the grid scan meets first, so the same grid always gives the same answer.

---

## 2. Choosing the tower: a greedy approach

### What "best" means

The value of a tower is the **coverage it adds**, and the price is its **cost**. So we compare towers by:

```
score = newly covered cells ÷ cost
```

"Newly covered" means the cell was NONE before and is WEAK or STRONG with the new tower. A cell that is already covered does not count again: a phone only uses the best tower, so a second signal on a covered cell adds nothing to coverage %.

### Small example (one candidate position, three types)

With 200 m cells, one cell is 0.04 km². Suppose the largest dead zone is big enough that each tower's circle lands fully on dead cells:

| Type | Range | Cells covered (≈ π·r² ÷ 0.04 km²) | Cost | Cells per ₹10 lakh |
|---|---|---|---|---|
| 5G mmWave | 0.5 km | ≈ 20 | ₹15 L | **13** |
| 5G mid-band | 2 km | ≈ 314 | ₹35 L | **90** |
| 4G LTE | 5 km | ≈ 1 963 | ₹25 L | **785** |

For pure coverage of a large empty area, 4G LTE wins by far. That matches real network planning: wide-area coverage comes from low-frequency macro cells, while mmWave adds *capacity* in busy spots (which this model does not measure).

If the dead zone is small (say 60 cells), even the LTE tower can only add 60 cells: 24 per ₹10 lakh. Now the mmWave cell, which may cover 20 of those cells for ₹15 L (13 per ₹10 lakh), comes much closer. Small zones can change which type is the best buy.

### Which positions are tried?

Trying every cell of the project with every type would be thousands of full recalculations. Instead, the candidates are positions where a new tower is likely to help:

1. **The zone's centre cell**: usually the best single spot.
2. **A 5 × 5 grid of points over the zone's bounding box**, stretched by 20 % on each side ("in and around" the zone), so a tower at the edge can also cover neighbouring dead cells.
3. **About 24 dead cells spread evenly through the zone**, so oddly shaped zones are sampled too.

Positions outside the project area, or inside a [no-build zone](#3-no-build-zones-keeping-suggestions-out-of-the-sea), are dropped. That gives about 50 positions × 3 types ≈ **150 candidates**.

**Fast evaluation:** each candidate is scored *incrementally*. Only cells within the candidate's range are checked, and each one compares the candidate's signal with that cell's current best signal from the coverage grid. There is no need to recompute the whole grid 150 times. Only the winner gets a full recalculation, for the exact "coverage after" figure.

### Why "greedy"?

A **greedy algorithm** makes the best choice for *this* step only and never revisits it. Asking for one suggestion, accepting it and asking again builds a plan tower by tower, each time picking the best next tower.

**Pros:** simple, fast (milliseconds), easy to explain, and often close to optimal.

**Cons:** greedy is not always optimal for several towers together. Example: one LTE tower in the middle of two dead zones is the best *single* choice. But two mid-band towers, one in each zone, might cover both zones completely for a lower total cost. Greedy cannot see that, because it never plans two steps ahead. Finding the truly best set of towers is a hard optimisation problem (related to the *set cover* problem), and exact solutions grow too slow for real projects. Greedy is the standard practical answer: for set cover it is known to stay within a small factor of the best possible answer.

### Limits to know

- **The model does not know land from water by itself.** Without help, the sea inside a coastal project, a lake or a forest reserve is simply "dead zone", so the biggest gap can be in the water and the suggestion can land there. The planner tells the model with **no-build zones** (section 3). Real tools also use land-use and terrain data; this project keeps it to rectangles a planner draws.
- Suggestions are proposals for a planner to review, never automatic decisions.
- Only coverage counts. Capacity (how many users a tower serves), interference and site availability are not modelled.
- Greedy plans one tower at a time (see "Why greedy?" above).

### What the API returns (suggest)

`POST /api/v1/projects/{id}/suggest` does **not** create a tower. It returns a proposal:

- the suggested tower: type, position and default values
- coverage % **before** and **after**, and the gain
- the **added cost**
- the dead zone it targets (size, area, centre)
- how many candidates were evaluated and how long it took

If there are no dead zones, or no candidate improves coverage, the response says so instead of suggesting a useless tower. In the app, **Accept** creates the tower through the normal tower API, and **Dismiss** discards the proposal.

---

## 3. No-build zones: keeping suggestions out of the sea

### The problem

A coastal project such as Trivandrum includes part of the Arabian Sea. To the coverage grid, sea cells are just NONE cells, and a large empty sea is often the **biggest dead zone**. Without any extra rule, "Suggest tower" happily proposes a tower in the water, or right on the beach so that its circle covers as much sea as possible.

### What a no-build zone is

A **rectangle inside the project** (name + south, west, north, east bounds) where no tower may stand: the sea, a lake, an airport, a forest reserve. A project can have up to 50. In the app, **Draw no-build zone** turns the next drag on the map into a rectangle (the part outside the project is cut off); zones are shown as grey hatched areas, and clicking one lets you rename or delete it.

API: `GET / POST /api/v1/projects/{id}/no-build-zones`, `PUT / DELETE …/no-build-zones/{zoneId}` (owner only, like towers).

### Rule 1: no tower inside a zone, ever

- Creating or moving a tower to a point inside a zone (the border counts as inside) is refused with *"The tower is inside the no-build zone "Arabian Sea". Choose a location outside it."* On the map, a tower dragged into a zone snaps back with that message.
- The other way round, a zone cannot be drawn over existing towers (*"1 tower(s) stand inside this no-build zone. Move or delete them first."*), and a project cannot be shrunk so that a zone sticks out of it.
- So "no tower inside a zone" is always true in the database, not just in the UI.

### Rule 2: the suggestion ignores the zones' cells completely

Simply dropping candidate positions inside zones is **not enough**. The sea would still be the biggest dead zone, and the algorithm would put the tower on the beach to cover as much water as possible. So zone cells are taken out of all three steps:

| Step | Without zones | With zones |
|---|---|---|
| BFS dead-zone search | sea cells are dead → the sea is the biggest zone | cells inside a zone are marked **visited before BFS starts**, so they never join a dead zone; a zone can also split a dead area in two |
| Candidate positions | any point in the project | points inside a zone are dropped |
| Score (newly covered cells ÷ cost) | covering sea cells counts | covering a zone cell earns **nothing** |

In code this is one boolean mask over the grid (`CoverageModel.excludedCells`): `true` for every cell whose centre lies in a zone. The detector and the scorer both skip those cells.

**Small example.** In the 6 × 6 grid from section 1, mark columns 4–5 as a zone (the sea). Zone B lies completely in it, so it disappears; the largest remaining dead zone is A (4 cells), and that is where the next tower goes.

If every dead cell is inside a zone, the answer is *"No dead zones outside the no-build zones: every buildable area already has coverage."*

### What does not change

- The **coverage %** still counts every cell of the project, sea included: the map shows the honest signal picture. Zones only decide where towers may go and what is worth covering.
- Zones do not affect the coverage cache, because they do not change any signal value.
- Duplicating a project copies its zones; deleting a project deletes them.

### Demo tip

For a coastal area such as Trivandrum, first draw a zone over the water west of the coastline (e.g. "Arabian Sea"). From then on every suggestion lands on land.

