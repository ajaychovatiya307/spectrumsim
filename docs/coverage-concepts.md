# Coverage concepts

How SpectrumSim decides whether a spot on the map has **strong**, **weak** or **no** mobile signal.
Every idea below is explained with small numbers you can check on a calculator.

The engine does four things:

1. Split the project area into a **grid** of small square cells.
2. For each cell, measure the **distance** to every tower (Haversine formula).
3. Turn distance and frequency into **signal loss** (Free Space Path Loss).
4. Subtract the loss from the tower's power to get the **received signal** (dBm), keep the strongest tower, and label the cell STRONG, WEAK or NONE.

---

## 1. Decibels and dBm: why the numbers are negative

Radio power varies over huge ranges: a tower transmits about 20 watts, while a phone can still work with a billionth of a milliwatt. Writing such numbers directly is impractical, so engineers use a **logarithmic** scale.

- **dB (decibel)** is a *ratio*. Every **+3 dB doubles** the power, every **+10 dB multiplies it by 10**, and **−10 dB divides it by 10**.
- **dBm** is power compared with **1 milliwatt**: `dBm = 10 × log10(power in mW)`.

| Power | dBm |
|---|---|
| 1 mW | 0 dBm |
| 1 W (1000 mW) | 30 dBm |
| 20 W (a 5G mid-band tower) | 43 dBm |
| 0.000000003 mW | −85 dBm (good phone signal) |

The big win: **multiplying powers becomes adding dB**. So instead of "power × gain ÷ loss", we simply write:

```
received (dBm) = transmit power (dBm) + antenna gain (dB) − losses (dB)
```

That is why phone signal values are negative: the phone receives far *less* than 1 mW.

---

## 2. Haversine distance: how far is a cell from a tower?

Latitude and longitude are angles on a sphere, so we cannot use Pythagoras on them directly. The **Haversine formula** gives the shortest distance over the Earth's surface (the "great-circle" distance):

```
a = sin²(Δlat / 2) + cos(lat1) × cos(lat2) × sin²(Δlng / 2)
distance = 2 × R × asin(√a)          R = 6371 km (mean Earth radius)
```

Angles must be in **radians** (`degrees × π / 180`).

**Example 1 – Trivandrum to Kochi**
Trivandrum (8.5241, 76.9366) → Kochi (9.9312, 76.2673): **≈ 172.8 km**. The road distance is longer, but this is the straight line over the globe.

**Example 2 – two towers in the city**
Pattom (8.523, 76.940) → East Fort (8.483, 76.948): **≈ 4.53 km**.

**Quick sanity check you can do in your head:** one degree of latitude is always ≈ **111.3 km**. One degree of longitude is 111.3 km × cos(latitude), which is about 110 km in Trivandrum but shrinks to 0 at the poles. That is why the engine computes the grid's longitude step separately.

> Why not a flat-Earth approximation? Over a few kilometres it would be almost the same, but Haversine is still cheap and stays correct for any project anywhere on Earth, so there is no reason to cut corners.

---

## 3. Free Space Path Loss (FSPL): how much signal is lost on the way?

A radio wave spreads out like a growing balloon: the same energy covers a bigger and bigger surface, so less of it reaches any one point. **FSPL** is that loss in perfectly open space:

```
FSPL (dB) = 20 × log10(distance in km) + 20 × log10(frequency in MHz) + 32.44
```

(32.44 is a constant that makes the units km and MHz work out.)

Two rules fall out of the formula:

**Rule A – double the distance → 6 dB more loss** (4× less power), because 20 × log10(2) ≈ 6.

| Distance (3.5 GHz) | FSPL |
|---|---|
| 0.5 km | 97.3 dB |
| 1 km | 103.3 dB |
| 2 km | 109.3 dB |
| 4 km | 115.4 dB |

**Rule B – higher frequency → more loss at the same distance.**

| Frequency (at 1 km) | FSPL |
|---|---|
| 1800 MHz (4G LTE) | 97.6 dB |
| 3500 MHz (5G mid-band) | 103.3 dB |
| 28 000 MHz (5G mmWave) | 121.4 dB |

That 24 dB gap between LTE and mmWave is a factor of about 250 in power. It is the main reason mmWave cells are small, while LTE towers cover several kilometres.

**Worked example:** a 3.5 GHz tower, 2 km away:
`20×log10(2) + 20×log10(3500) + 32.44 = 6.02 + 70.88 + 32.44 = 109.34 dB`.

---

## 4. Received signal strength (dBm)

```
received = transmit power + antenna gain − FSPL − environment loss
```

- **Transmit power:** from the tower (e.g. 43 dBm for 5G mid-band).
- **Antenna gain:** tower antennas focus energy towards the ground instead of the sky. Typical values: **17 dBi** for 4G/5G macro panels and **30 dBi** for mmWave beam-forming arrays. They are stored per tower type.
- **Environment loss:** FSPL assumes empty space, but real cities have walls, trees, bodies and cables. A single allowance of **40 dB** (configurable) keeps the model simple yet realistic.

**Worked example – 5G mid-band tower at 2 km**
`43 + 17 − 109.34 − 40 = −89.3 dBm` → **WEAK** (see thresholds below).

**Same tower at 1 km:** the loss is 6 dB smaller (Rule A), so −83.3 dBm → **STRONG**.

Signal at a quarter, half, and the full nominal range of each tower type:

| Type | ¼ range | ½ range | full range |
|---|---|---|---|
| 5G mmWave (0.5 km, 30 dBm, 30 dBi, 28 GHz) | −83.3 (STRONG) | −89.3 (WEAK) | −95.4 (WEAK) |
| 5G mid-band (2 km, 43 dBm, 17 dBi, 3.5 GHz) | −77.3 (STRONG) | −83.3 (STRONG) | −89.3 (WEAK) |
| 4G LTE (5 km, 46 dBm, 17 dBi, 1.8 GHz) | −76.5 (STRONG) | −82.5 (STRONG) | −88.5 (WEAK) |

So every tower is strong near its mast, weak towards the edge of its range, and ignored beyond its range (`rangeKm` is the planner's cut-off, e.g. for interference or a hill blocking the view).

### Classification thresholds (configurable in `application.yml`)

| Level | Rule | Meaning for a user |
|---|---|---|
| **STRONG** | ≥ −85 dBm | HD video, fast downloads |
| **WEAK** | ≥ −100 dBm | Calls and browsing work, video may buffer |
| **NONE** | < −100 dBm, or no tower in range | Dead zone |

**Many towers:** a phone connects to the best one, so each cell keeps only the **strongest** received signal. Signals are *not* added up.

---

## 5. Grid-based coverage

Calculating the signal at every possible point is impossible, so the area is divided into square **cells** (default **200 m × 200 m**, configurable). Each cell is represented by its **centre point**.

**Example – the default Trivandrum project (≈ 22.3 km × 22.0 km):**

- latitude step = 200 m ÷ 111 320 m ≈ **0.0018°** → 112 rows
- longitude step = 200 m ÷ (111 320 m × cos 8.52°) ≈ **0.00182°** → 110 columns
- **12 320 cells**

For each cell, the engine:

1. Skips towers that are obviously too far away (a cheap check in degrees before the exact Haversine).
2. Computes the received signal from each remaining tower within its range.
3. Keeps the strongest and labels the cell.

**Summary numbers**

- **Coverage %** = (STRONG + WEAK cells) ÷ all cells × 100. Example: 9 000 of 12 320 covered → **73.1 %**.
- **Dead zones** = number of NONE cells (3 320 in the example).
- **Total cost** = sum of all tower costs.
- **Calculation time** in milliseconds, logged on every run.

**Cost of the work:** cells × towers. 12 320 cells × 8 towers ≈ 100 000 signal calculations, which takes about a millisecond. To stay fast for large projects, the grid is capped (default **40 000 cells**): a bigger area automatically gets bigger cells, and the response reports the cell size actually used.

**Worst case the API allows:** the largest project (2° × 2° ≈ 222 km square) with the most towers (500).
- Without the cap: 200 m cells → ~1.2 million cells × 500 towers ≈ **615 million** calculations (tens of seconds, and a 90 MB response).
- With the cap: cells grow to ~1.1 km → 39 400 cells × 500 towers ≈ **19.7 million** calculations: **20 ms** on one thread, **3 ms** in parallel (measured, section 7).
- The cap itself cannot be configured above 1 000 000 cells, so a typo in the settings cannot remove the protection.

**Parallel streams:** every cell is independent of the others, which is ideal for parallel work. The engine uses Java `IntStream.range(...).parallel()`, so all CPU cores share the cells, but only when there is enough work (cells × towers ≥ 200 000). Section 7 shows why.

---

## 6. Limits of this model (good to say in an interview)

- FSPL plus a flat environment loss ignores terrain, building heights and reflections. Professional tools use models like **Okumura-Hata** or **3GPP 38.901**, or ray tracing with 3D maps.
- Antennas are treated as pointing in every direction (omni). Real sites usually have three 120° sectors.
- Interference between towers (SINR) and network load are not modelled.
- The model is deliberately simple, explainable and fast, which is right for comparing *plans*, not for certifying a network.

**Known limitation – shared thread pool for parallel calculations**

Parallel streams run on Java's single **common ForkJoinPool** (one worker per CPU core, minus one), shared by everything in the JVM that uses parallel streams. In plain words: if two users trigger a *large* calculation at the same moment, they take turns on the same CPU cores instead of each getting all of them.

Why this is acceptable here:
- **Nothing blocks or deadlocks.** The thread that started a calculation also works on it, so a request never waits idly on another request.
- **The coverage engine is the only user** of the common pool in this application.
- **The work is small and bounded:** at most ~20 million signal calculations (20 ms on one thread), small grids skip the pool entirely, and results are cached.
- **The same project is never computed twice at once:** concurrent requests for an uncached project wait for one shared calculation (`@Cacheable(sync = true)`) instead of all computing the same grid.

If calculations became much heavier (finer grids, terrain models), the next step would be a dedicated, size-limited executor for coverage jobs, or running them as background jobs with a queue. Running a parallel stream inside a custom `ForkJoinPool` also works, but it relies on undocumented JDK behaviour, so it is not used here.

---

## 7. Performance: sequential vs parallel

Measured with `CoverageEngineBenchmarkTest`:

```bash
cd backend
./mvnw test -Dgroups=benchmark -Dsurefire.excludedGroups= -Dtest=CoverageEngineBenchmarkTest
```

**Method:** the same random but fixed plan (seed 42, towers of all three types) for both modes; 3 warm-up runs so the JIT compiler has optimised the code; then the **median of 7** timed runs, alternating which mode goes first. Before timing, the test checks that both modes produce exactly the same grid. The benchmark is tagged `benchmark` and skipped in normal builds, because timings on shared CI machines are noisy and should never fail a build.

**Machine:** Apple M5 laptop, 10 CPU cores, Java 25 (Temurin), macOS. Two separate runs:

| Scenario | Cells | Towers | Sequential | Parallel | Speed-up (run 1 / run 2) |
|---|---:|---:|---:|---:|---:|
| Small: default 22 km project, 200 m cells | 12 320 | 8 | 1.2–1.3 ms | 1.5–1.9 ms | **0.7× / 0.8×** (slower) |
| Typical: same area, 50 m cells | 195 800 | 40 | 38–39 ms | 5.7–6.1 ms | **6.8× / 6.2×** |
| Large: 50 km metro area, 100 m cells | 247 995 | 150 | 72–75 ms | 10.5–10.7 ms | **7.1× / 6.8×** |
| Worst case: 2° × 2° project, 500 towers (capped to ~1.1 km cells) | 39 400 | 500 | 19.8 ms | 2.9 ms | **6.9×** (one run) |

**What the numbers say**

1. **Big grids:** about **7× faster** on 10 cores. That is not the ideal 10×, because some cores are "efficiency" cores, the threads have to be started and joined, and the results are collected into one list in order.
2. **Small grids:** parallel is *slower*. About 100 000 signal calculations take ~1 ms on one core; handing that out to 10 threads and collecting the results costs more than it saves.
3. **Either way it is fast:** even the large case takes 75 ms on a single core, and the result is cached (task 4.4), so it is computed once per change of the plan, not once per request.

**What we changed because of it:** the engine now decides by itself. It runs in parallel only when *cells × towers ≥ 200 000* (the small scenario is ~98 600, the typical one ~7.8 million), and stays on one thread otherwise. The log line of every calculation says which mode was used. Interview takeaway: **parallel streams are not free; measure before and after.**
