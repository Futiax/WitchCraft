# The symbols as lines, arcs and spirals

The 73 symbols of the mod (27 sigils, 46 signs), redrawn from their originals and taken apart:
162 connected components and 606 elementary strokes. No pixel art here: each symbol is a list of exact shapes.

## How to read an entry

- **Original**: the vectorised drawing from the wiki, with its original thickness.
- **Smoothed**: only the centre line is kept, redrawn with the same width for every symbol (2.6 out of 100). Lines are truly straight, arcs truly circular, symmetries exact.
- **Components**: one colour per connected piece.
- **Strokes**: one colour per type, with a small white dot at each end.
- **Overlay**: the original in light grey, with the strokes drawn thin on top of it.

| Type | Colour | Count | Definition |
| :--- | :--- | ---: | :--- |
| Line | blue | 369 | Straight segment. The angle is measured counterclockwise from the horizontal: 45° goes up to the right. |
| Arc | orange | 177 | Part of a circle: sweep in degrees and radius r. |
| Circle | green | 17 | Full turn. |
| Spiral | purple | 16 | Curve that turns one way only while tightening, measured in turns. |
| Dot | red | 26 | Small spot. All dots have the same size. |
| Disc | solid green | 1 | Large solid spot, only at the centre of Obliviation. |

Lengths and radii are given for a 100 × 100 drawing. There are four kinds of junction: **corner** (two or more ends meeting at an angle),
**smooth join** (two strokes that follow each other without an angle), **T-junction** (an end that stops on another stroke) and **crossing**.

The mean deviation is the average distance between the centre line of the original and the new one, out of 100. It ranges from 0.08 to 0.68.

## Families

| Family | Count | Symbols |
| :--- | ---: | :--- |
| Lines only | 32 | Fire, Light, Earth, Flower, Freezing, Flickering Light, Lightning, Columns, Levitation, Pulling, Regions, Partition, Refuse, Sights Set, Crosshair, Projection, Crushing, Convergence, Aeriforms Defined, Entwining, Cooling, Collection, Expansion, Link, Piercing, Selection, Reflection, Gathering, Strengthening, Detection, Envelopment, Diamond |
| Lines and arcs | 23 | Water, Repetition, Calling, Sword, Sand, Doorways, Flower (Water Dragon), Flower (Light), Flower (Water Rose), Dispersion, Dancing Puppets, Immobility, Glaives, Rain, Stability and Level Planes, Stretch, Holding, Pointing, Wind (Sign), Repetition (Sign), Concealment, Mimicry, Stillness |
| Lines and circles, no arc | 3 | Orb, Windows, Solidification |
| Arcs or circles only | 7 | Purification, Bridging, Obliviation, Billow, Launch, Coil, Binding |
| With a spiral | 8 | Wind, Aeriforms, Wind Underfoot, Whorling Wind, Guidance, Undulation, Smoke, Purification (Sign) |

Dots are ignored in this classification.

## Recurring compound shapes

| Shape | Made of | Symbols |
| :--- | :--- | :--- |
| S-curve | arc, line, arc | Water, Sword, Undulation, Holding |
| Double spiral | spiral, line, spiral | Wind, Aeriforms, Wind Underfoot |
| Teardrop | two lines and an arc | Water, Flower (Water Dragon) |
| Almond eye | two arcs and a dot | Concealment |
| Triangle | three lines | Fire, Whorling Wind, Convergence, Strengthening, Pulling, Partition |
| Diamond | four lines | Light, Calling, Refuse, Sights Set, Piercing, Diamond |
| Pentagon with rays | ten lines | the four flowers |
| Arch or rounded U | lines and corner arcs | Doorways, Stillness, Glaives |

## Choices made by hand

- **Concealment**: the four eyes share exactly the same almond shape, with pointed corners. The left and right ones are farther from the centre than the top and bottom ones, as in the original.
- **Dancing Puppets**: ring and small circles set by hand so that everything touches, as in the original.
- **Wind Underfoot**: the hardest one to separate. The original is thick and its strokes melt into each other where the arcs meet the spirals.
- **Launch** and **Whorling Wind** deviate the most, because their originals are irregular or not quite symmetrical.
- **Undulation**: the central S sits slightly to the left and above the axis of the side shapes, as in the original.
- **Repetition** exists both as a sigil and as a sign with the same drawing: shape alone cannot tell them apart.

The same data in a machine-readable form: [`strokes.json`](strokes.json).

# Sigils

## Sigils — Primary tetrad

### Fire

`fire` · 1 component · 6 strokes · mean deviation 0.23

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="sigils/primary_tetrad/fire.svg" width="140" alt="fire"> | <img src="strokes/fire_smooth.svg" width="140" alt="fire"> | <img src="strokes/fire_components.svg" width="140" alt="fire"> | <img src="strokes/fire_strokes.svg" width="140" alt="fire"> | <img src="strokes/fire_overlay.svg" width="140" alt="fire"> |

A triangle pointing up, with a ray leaving the middle of each side.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **6 lines**: 1 horizontal, 1 vertical, 4 oblique (34°, 60°, 120°, 146°) | 3 corners, 3 T-junctions |

### Light

`light` · 1 component · 12 strokes · mean deviation 0.46

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="sigils/primary_tetrad/light.svg" width="140" alt="light"> | <img src="strokes/light_smooth.svg" width="140" alt="light"> | <img src="strokes/light_components.svg" width="140" alt="light"> | <img src="strokes/light_strokes.svg" width="140" alt="light"> | <img src="strokes/light_overlay.svg" width="140" alt="light"> |

A square, a second square turned by 45° resting on the middles of its sides, and a ray on each point.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **12 lines**: 4 horizontal, 4 vertical, 4 oblique (45°, 135°) | 4 corners, 4 T-junctions |

### Water

`water` · 3 components · 9 strokes · mean deviation 0.31

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="sigils/primary_tetrad/water.svg" width="140" alt="water"> | <img src="strokes/water_smooth.svg" width="140" alt="water"> | <img src="strokes/water_components.svg" width="140" alt="water"> | <img src="strokes/water_strokes.svg" width="140" alt="water"> | <img src="strokes/water_overlay.svg" width="140" alt="water"> |

An S-curve (arc, line, arc) between two teardrops set head to tail.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **1 line**: 1 oblique (113°)<br>**2 arcs**: 2 of 109° (r 18) | 2 smooth joins |
| 2 × (orange, green) | **2 lines**: 2 oblique (75°, 105°)<br>**1 arc**: 1 of 217° (r 8) | 1 corner, 2 smooth joins |

### Earth

`earth` · 4 components · 9 strokes · mean deviation 0.15

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="sigils/primary_tetrad/earth.svg" width="140" alt="earth"> | <img src="strokes/earth_smooth.svg" width="140" alt="earth"> | <img src="strokes/earth_components.svg" width="140" alt="earth"> | <img src="strokes/earth_strokes.svg" width="140" alt="earth"> | <img src="strokes/earth_overlay.svg" width="140" alt="earth"> |

A bar carried by a shaft, two bent arms meeting at the foot of the shaft, a separate ground line and two dots.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **6 lines**: 1 horizontal, 1 vertical, 4 oblique (36°, 45°, 135°, 144°) | 3 corners, 1 T-junction |
| orange | **1 line**: 1 horizontal | — |
| 2 × (green, red) | **1 dot** | — |

### Wind

`wind` · 7 components · 9 strokes · mean deviation 0.19

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="sigils/primary_tetrad/wind.svg" width="140" alt="wind"> | <img src="strokes/wind_smooth.svg" width="140" alt="wind"> | <img src="strokes/wind_components.svg" width="140" alt="wind"> | <img src="strokes/wind_strokes.svg" width="140" alt="wind"> | <img src="strokes/wind_overlay.svg" width="140" alt="wind"> |

An S made of two spirals joined by a line, with three dashes on each side.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **1 line**: 1 oblique (146°)<br>**2 spirals**: 1.4 turns each | 2 smooth joins |
| 2 × (orange, green) | **1 line**: 1 horizontal | — |
| 2 × (red, ochre) | **1 line**: 1 oblique (135°) | — |
| 2 × (purple, teal) | **1 line**: 1 oblique (45°) | — |

### Aeriforms

`aeriforms` · 7 components · 17 strokes · mean deviation 0.30

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="sigils/primary_tetrad/aeriforms.svg" width="140" alt="aeriforms"> | <img src="strokes/aeriforms_smooth.svg" width="140" alt="aeriforms"> | <img src="strokes/aeriforms_components.svg" width="140" alt="aeriforms"> | <img src="strokes/aeriforms_strokes.svg" width="140" alt="aeriforms"> | <img src="strokes/aeriforms_overlay.svg" width="140" alt="aeriforms"> |

The same S as Wind, a fan of five lines on each side and four dots.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **1 line**: 1 oblique (146°)<br>**2 spirals**: 1.3 turns each | 2 smooth joins |
| 2 × (orange, green) | **5 lines**: 1 horizontal, 4 oblique (37°, 74°, 106°, 143°) | 1 corner |
| 4 × (red, purple, teal, ochre) | **1 dot** | — |

### Wind Underfoot

`wind_underfoot` · 1 component · 9 strokes · mean deviation 0.31

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="sigils/primary_tetrad/wind_underfoot.svg" width="140" alt="wind_underfoot"> | <img src="strokes/wind_underfoot_smooth.svg" width="140" alt="wind_underfoot"> | <img src="strokes/wind_underfoot_components.svg" width="140" alt="wind_underfoot"> | <img src="strokes/wind_underfoot_strokes.svg" width="140" alt="wind_underfoot"> | <img src="strokes/wind_underfoot_overlay.svg" width="140" alt="wind_underfoot"> |

The S of Wind, wound much tighter and wrapped in three arcs on each side.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **1 line**: 1 oblique (143°)<br>**6 arcs**: 2 of 159° (r 31), 2 of 135° (r 23), 2 of 127° (r 16)<br>**2 spirals**: 2.2 turns each | 2 smooth joins, 12 T-junctions |

### Whorling Wind

`whorling_wind` · 1 component · 9 strokes · mean deviation 0.50

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="sigils/primary_tetrad/whorling_wind.svg" width="140" alt="whorling_wind"> | <img src="strokes/whorling_wind_smooth.svg" width="140" alt="whorling_wind"> | <img src="strokes/whorling_wind_components.svg" width="140" alt="whorling_wind"> | <img src="strokes/whorling_wind_strokes.svg" width="140" alt="whorling_wind"> | <img src="strokes/whorling_wind_overlay.svg" width="140" alt="whorling_wind"> |

A triangle whose corners are small circles, each one extended by a spiral.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **3 lines**: 1 horizontal, 2 oblique (60°, 120°)<br>**3 circles**: r 4<br>**3 spirals**: 1.0 turns each | 9 T-junctions |

## Sigils — Time

### Repetition

`repetition` · 2 components · 8 strokes · mean deviation 0.16

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="sigils/time/repetition.svg" width="140" alt="repetition"> | <img src="strokes/repetition_smooth.svg" width="140" alt="repetition"> | <img src="strokes/repetition_components.svg" width="140" alt="repetition"> | <img src="strokes/repetition_strokes.svg" width="140" alt="repetition"> | <img src="strokes/repetition_overlay.svg" width="140" alt="repetition"> |

A circle crossed by two hooks (line, line, arc) in point symmetry, with a dot in the middle.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **4 lines**: 4 oblique (45°, 140°)<br>**2 arcs**: 2 of 105° (r 13)<br>**1 circle**: r 28 | 2 smooth joins, 2 T-junctions |
| orange | **1 dot** | — |

## Sigils — Miscellaneous

### Guidance

`guidance` · 1 component · 10 strokes · mean deviation 0.32

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="sigils/miscellaneous/guidance.svg" width="140" alt="guidance"> | <img src="strokes/guidance_smooth.svg" width="140" alt="guidance"> | <img src="strokes/guidance_components.svg" width="140" alt="guidance"> | <img src="strokes/guidance_strokes.svg" width="140" alt="guidance"> | <img src="strokes/guidance_overlay.svg" width="140" alt="guidance"> |

A bar and a shaft that wind into a spiral, down to a double arrow pointing down.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **8 lines**: 2 horizontal, 2 vertical, 4 oblique (51°, 129°)<br>**1 arc**: 1 of 126° (r 6)<br>**1 spiral**: 1.9 turns | 4 corners, 2 smooth joins, 2 T-junctions, 1 crossing |

### Calling

`calling` · 3 components · 14 strokes · mean deviation 0.13

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="sigils/miscellaneous/calling.svg" width="140" alt="calling"> | <img src="strokes/calling_smooth.svg" width="140" alt="calling"> | <img src="strokes/calling_components.svg" width="140" alt="calling"> | <img src="strokes/calling_strokes.svg" width="140" alt="calling"> | <img src="strokes/calling_overlay.svg" width="140" alt="calling"> |

A diamond between two arcs that turn their backs on each other, each crossed by a closed half disc.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| 2 × (blue, orange) | **1 line**: 1 vertical<br>**4 arcs**: 2 of 53° (r 30), 2 of 43° (r 55) | 3 corners |
| green | **4 lines**: 4 oblique (50°, 130°) | 4 corners |

### Purification

`purification` · 1 component · 24 strokes · mean deviation 0.39

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="sigils/miscellaneous/purification.svg" width="140" alt="purification"> | <img src="strokes/purification_smooth.svg" width="140" alt="purification"> | <img src="strokes/purification_components.svg" width="140" alt="purification"> | <img src="strokes/purification_strokes.svg" width="140" alt="purification"> | <img src="strokes/purification_overlay.svg" width="140" alt="purification"> |

Eight identical hooks in a ring: a hollow, a claw and a long flame, all made of arcs.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **24 arcs**: 8 of 142° (r 4), 8 of 136° (r 8), 8 of 71° (r 24) | 8 corners, 8 T-junctions |

### Sword

`sword` · 1 component · 6 strokes · mean deviation 0.26

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="sigils/miscellaneous/sword.svg" width="140" alt="sword"> | <img src="strokes/sword_smooth.svg" width="140" alt="sword"> | <img src="strokes/sword_components.svg" width="140" alt="sword"> | <img src="strokes/sword_strokes.svg" width="140" alt="sword"> | <img src="strokes/sword_overlay.svg" width="140" alt="sword"> |

A straight shaft crossed at its centre by a very stretched S-curve.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **4 lines**: 3 vertical, 1 oblique (137°)<br>**2 arcs**: 2 of 49° (r 20) | 4 smooth joins, 1 crossing |

### Bridging

`bridging` · 1 component · 7 strokes · mean deviation 0.22

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="sigils/miscellaneous/bridging.svg" width="140" alt="bridging"> | <img src="strokes/bridging_smooth.svg" width="140" alt="bridging"> | <img src="strokes/bridging_components.svg" width="140" alt="bridging"> | <img src="strokes/bridging_strokes.svg" width="140" alt="bridging"> | <img src="strokes/bridging_overlay.svg" width="140" alt="bridging"> |

A large bridge arc carrying six small arcs, grouped in pairs.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **7 arcs**: 1 of 114° (r 49), 2 of 72° (r 17), 2 of 72° (r 20), 2 of 70° (r 18) | 3 T-junctions, 2 crossings |

### Sand

`sand` · 5 components · 13 strokes · mean deviation 0.33

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="sigils/miscellaneous/sand.svg" width="140" alt="sand"> | <img src="strokes/sand_smooth.svg" width="140" alt="sand"> | <img src="strokes/sand_components.svg" width="140" alt="sand"> | <img src="strokes/sand_strokes.svg" width="140" alt="sand"> | <img src="strokes/sand_overlay.svg" width="140" alt="sand"> |

A shaft with two loops forming an S (line, half circle, line), and a chevron and a dot on each side.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **5 lines**: 4 horizontal, 1 vertical<br>**2 arcs**: 2 of 185° (r 12) | 4 T-junctions |
| 2 × (orange, green) | **2 lines**: 2 oblique (44°, 136°) | 1 corner |
| 2 × (red, purple) | **1 dot** | — |

### Undulation

`undulation` · 9 components · 17 strokes · mean deviation 0.24

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="sigils/miscellaneous/undulation.svg" width="140" alt="undulation"> | <img src="strokes/undulation_smooth.svg" width="140" alt="undulation"> | <img src="strokes/undulation_components.svg" width="140" alt="undulation"> | <img src="strokes/undulation_strokes.svg" width="140" alt="undulation"> | <img src="strokes/undulation_overlay.svg" width="140" alt="undulation"> |

A central S; on each side a brace with two spirals, a plain brace, an arc and a dot.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **1 line**: 1 oblique (135°)<br>**2 arcs**: 2 of 232° (r 8) | 2 smooth joins |
| 2 × (orange, green) | **2 arcs**: 2 of 88° (r 10) | 1 corner |
| 2 × (red, purple) | **1 line**: 1 horizontal<br>**2 spirals**: 1.0 turns each | 1 corner |
| 2 × (teal, ochre) | **1 arc**: 1 of 124° (r 5) | — |
| 2 × (pink, grey) | **1 dot** | — |

### Doorways

`doorways` · 5 components · 15 strokes · mean deviation 0.14

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="sigils/miscellaneous/doorways.svg" width="140" alt="doorways"> | <img src="strokes/doorways_smooth.svg" width="140" alt="doorways"> | <img src="strokes/doorways_components.svg" width="140" alt="doorways"> | <img src="strokes/doorways_strokes.svg" width="140" alt="doorways"> | <img src="strokes/doorways_overlay.svg" width="140" alt="doorways"> |

A shaft carrying two arches with rounded corners, and four dots.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **7 lines**: 2 horizontal, 5 vertical<br>**4 arcs**: 4 of 93° (r 9) | 8 smooth joins, 2 crossings |
| 4 × (orange, green, red, purple) | **1 dot** | — |

### Obliviation

`obliviation` · 3 components · 3 strokes · mean deviation 0.11

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="sigils/miscellaneous/obliviation.svg" width="140" alt="obliviation"> | <img src="strokes/obliviation_smooth.svg" width="140" alt="obliviation"> | <img src="strokes/obliviation_components.svg" width="140" alt="obliviation"> | <img src="strokes/obliviation_strokes.svg" width="140" alt="obliviation"> | <img src="strokes/obliviation_overlay.svg" width="140" alt="obliviation"> |

A target: one solid disc and two concentric circles.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **1 circle**: r 34 | — |
| orange | **1 circle**: r 21 | — |
| green | **1 disc**: r 9 | — |

## Sigils — Decorative

### Flower

`flower` · 1 component · 10 strokes · mean deviation 0.11

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="sigils/decorative/flower.svg" width="140" alt="flower"> | <img src="strokes/flower_smooth.svg" width="140" alt="flower"> | <img src="strokes/flower_components.svg" width="140" alt="flower"> | <img src="strokes/flower_strokes.svg" width="140" alt="flower"> | <img src="strokes/flower_overlay.svg" width="140" alt="flower"> |

A pentagon with a ray on each corner.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **10 lines**: 1 horizontal, 1 vertical, 8 oblique (18°, 36°, 54°, 72°, 108°, 126°, 144°, 162°) | 5 corners |

### Flower (Water Dragon)

`flower_water_dragon` · 6 components · 25 strokes · mean deviation 0.12

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="sigils/decorative/flower_water_dragon.svg" width="140" alt="flower_water_dragon"> | <img src="strokes/flower_water_dragon_smooth.svg" width="140" alt="flower_water_dragon"> | <img src="strokes/flower_water_dragon_components.svg" width="140" alt="flower_water_dragon"> | <img src="strokes/flower_water_dragon_strokes.svg" width="140" alt="flower_water_dragon"> | <img src="strokes/flower_water_dragon_overlay.svg" width="140" alt="flower_water_dragon"> |

The flower, with a teardrop facing each side.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **10 lines**: 1 horizontal, 1 vertical, 8 oblique (18°, 36°, 54°, 72°, 108°, 126°, 144°, 162°) | 5 corners |
| orange | **2 lines**: 2 oblique (64°, 116°)<br>**1 arc**: 1 of 186° (r 2) | 3 corners |
| green | **2 lines**: 2 oblique (100°, 152°)<br>**1 arc**: 1 of 186° (r 2) | 3 corners |
| red | **2 lines**: 2 oblique (28°, 80°)<br>**1 arc**: 1 of 186° (r 2) | 3 corners |
| purple | **2 lines**: 2 oblique (44°, 172°)<br>**1 arc**: 1 of 186° (r 2) | 3 corners |
| teal | **2 lines**: 2 oblique (8°, 136°)<br>**1 arc**: 1 of 186° (r 2) | 3 corners |

### Flower (Light)

`flower_light` · 6 components · 25 strokes · mean deviation 0.12

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="sigils/decorative/flower_light.svg" width="140" alt="flower_light"> | <img src="strokes/flower_light_smooth.svg" width="140" alt="flower_light"> | <img src="strokes/flower_light_components.svg" width="140" alt="flower_light"> | <img src="strokes/flower_light_strokes.svg" width="140" alt="flower_light"> | <img src="strokes/flower_light_overlay.svg" width="140" alt="flower_light"> |

The flower, with a ray facing each side that carries two hooked arcs.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **10 lines**: 1 horizontal, 1 vertical, 8 oblique (18°, 36°, 54°, 72°, 108°, 126°, 144°, 162°) | 5 corners |
| orange | **1 line**: 1 oblique (18°)<br>**2 arcs**: 2 of 175° (r 5) | 1 corner |
| green | **1 line**: 1 oblique (162°)<br>**2 arcs**: 2 of 175° (r 5) | 1 corner |
| red | **1 line**: 1 oblique (126°)<br>**2 arcs**: 2 of 175° (r 5) | 1 corner |
| purple | **1 line**: 1 oblique (54°)<br>**2 arcs**: 2 of 175° (r 5) | 1 corner |
| teal | **1 line**: 1 vertical<br>**2 arcs**: 2 of 175° (r 5) | 1 corner |

### Flower (Water Rose)

`flower_water_rose` · 6 components · 30 strokes · mean deviation 0.13

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="sigils/decorative/flower_water_rose.svg" width="140" alt="flower_water_rose"> | <img src="strokes/flower_water_rose_smooth.svg" width="140" alt="flower_water_rose"> | <img src="strokes/flower_water_rose_components.svg" width="140" alt="flower_water_rose"> | <img src="strokes/flower_water_rose_strokes.svg" width="140" alt="flower_water_rose"> | <img src="strokes/flower_water_rose_overlay.svg" width="140" alt="flower_water_rose"> |

The flower, with four interlaced arcs facing each side.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **10 lines**: 1 horizontal, 1 vertical, 8 oblique (18°, 36°, 54°, 72°, 108°, 126°, 144°, 162°) | 5 corners |
| 5 × (orange, green, red, purple, teal) | **4 arcs**: 2 of 67° (r 15), 2 of 43° (r 14) | 1 corner, 3 crossings |

## Sigils — Unofficial

### Freezing

`freezing` · 1 component · 6 strokes · mean deviation 0.12

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="sigils/unofficial/freezing.svg" width="140" alt="freezing"> | <img src="strokes/freezing_smooth.svg" width="140" alt="freezing"> | <img src="strokes/freezing_components.svg" width="140" alt="freezing"> | <img src="strokes/freezing_strokes.svg" width="140" alt="freezing"> | <img src="strokes/freezing_overlay.svg" width="140" alt="freezing"> |

A lattice of three lines along each diagonal.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **6 lines**: 6 oblique (45°, 135°) | 9 crossings |

### Smoke

`smoke` · 1 component · 5 strokes · mean deviation 0.28

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="sigils/unofficial/smoke.svg" width="140" alt="smoke"> | <img src="strokes/smoke_smooth.svg" width="140" alt="smoke"> | <img src="strokes/smoke_components.svg" width="140" alt="smoke"> | <img src="strokes/smoke_strokes.svg" width="140" alt="smoke"> | <img src="strokes/smoke_overlay.svg" width="140" alt="smoke"> |

A cloud of three large arcs closed by a spiral, with one inner curve.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **4 arcs**: 2 of 198° (r 18), 1 of 152° (r 18), 1 of 96° (r 30)<br>**1 spiral**: 1.4 turns | 4 corners |

### Flickering Light

`flickering_light` · 1 component · 12 strokes · mean deviation 0.42

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="sigils/unofficial/flickering_light.svg" width="140" alt="flickering_light"> | <img src="strokes/flickering_light_smooth.svg" width="140" alt="flickering_light"> | <img src="strokes/flickering_light_components.svg" width="140" alt="flickering_light"> | <img src="strokes/flickering_light_strokes.svg" width="140" alt="flickering_light"> | <img src="strokes/flickering_light_overlay.svg" width="140" alt="flickering_light"> |

A six-pointed star made of twelve lines.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **12 lines**: 4 horizontal, 8 oblique (61°, 64°, 116°, 119°) | 12 corners |

### Lightning

`lightning` · 1 component · 7 strokes · mean deviation 0.17

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="sigils/unofficial/lightning.svg" width="140" alt="lightning"> | <img src="strokes/lightning_smooth.svg" width="140" alt="lightning"> | <img src="strokes/lightning_components.svg" width="140" alt="lightning"> | <img src="strokes/lightning_strokes.svg" width="140" alt="lightning"> | <img src="strokes/lightning_overlay.svg" width="140" alt="lightning"> |

A zigzag of seven lines.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **7 lines**: 3 horizontal, 4 oblique (35°, 37°) | 6 corners |

### Billow

`billow` · 1 component · 12 strokes · mean deviation 0.26

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="sigils/unofficial/billow.svg" width="140" alt="billow"> | <img src="strokes/billow_smooth.svg" width="140" alt="billow"> | <img src="strokes/billow_components.svg" width="140" alt="billow"> | <img src="strokes/billow_strokes.svg" width="140" alt="billow"> | <img src="strokes/billow_overlay.svg" width="140" alt="billow"> |

Four petals, each made of one large arc and two nearly straight arcs.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **12 arcs**: 4 of 225° (r 12), 8 of 14° (r 106) | 1 corner, 8 smooth joins |

# Signs

## Signs — Directional

### Columns

`columns` · 1 component · 2 strokes · mean deviation 0.31

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/directional/columns.svg" width="140" alt="columns"> | <img src="strokes/columns_smooth.svg" width="140" alt="columns"> | <img src="strokes/columns_components.svg" width="140" alt="columns"> | <img src="strokes/columns_strokes.svg" width="140" alt="columns"> | <img src="strokes/columns_overlay.svg" width="140" alt="columns"> |

An upside-down T: a shaft on a base.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **2 lines**: 1 horizontal, 1 vertical | 1 T-junction |

### Levitation

`levitation` · 1 component · 4 strokes · mean deviation 0.47

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/directional/levitation.svg" width="140" alt="levitation"> | <img src="strokes/levitation_smooth.svg" width="140" alt="levitation"> | <img src="strokes/levitation_components.svg" width="140" alt="levitation"> | <img src="strokes/levitation_strokes.svg" width="140" alt="levitation"> | <img src="strokes/levitation_overlay.svg" width="140" alt="levitation"> |

An arrow pointing up, on a base.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **4 lines**: 1 horizontal, 1 vertical, 2 oblique (48°, 132°) | 1 corner, 1 T-junction |

### Pulling

`pulling` · 1 component · 6 strokes · mean deviation 0.36

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/directional/pulling.svg" width="140" alt="pulling"> | <img src="strokes/pulling_smooth.svg" width="140" alt="pulling"> | <img src="strokes/pulling_components.svg" width="140" alt="pulling"> | <img src="strokes/pulling_strokes.svg" width="140" alt="pulling"> | <img src="strokes/pulling_overlay.svg" width="140" alt="pulling"> |

An arrow pointing down with two heads: a triangle, then a chevron.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **6 lines**: 1 horizontal, 1 vertical, 4 oblique (45°, 55°, 125°, 135°) | 3 corners, 1 T-junction, 1 crossing |

### Regions

`regions` · 1 component · 2 strokes · mean deviation 0.18

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/directional/regions.svg" width="140" alt="regions"> | <img src="strokes/regions_smooth.svg" width="140" alt="regions"> | <img src="strokes/regions_components.svg" width="140" alt="regions"> | <img src="strokes/regions_strokes.svg" width="140" alt="regions"> | <img src="strokes/regions_overlay.svg" width="140" alt="regions"> |

A chevron.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **2 lines**: 2 oblique (53°, 127°) | 1 corner |

### Partition

`partition` · 2 components · 8 strokes · mean deviation 0.24

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/directional/partition.svg" width="140" alt="partition"> | <img src="strokes/partition_smooth.svg" width="140" alt="partition"> | <img src="strokes/partition_components.svg" width="140" alt="partition"> | <img src="strokes/partition_strokes.svg" width="140" alt="partition"> | <img src="strokes/partition_overlay.svg" width="140" alt="partition"> |

Two parallel broken lines, the upper one topped by a small triangle.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **5 lines**: 1 horizontal, 4 oblique (49°, 50°, 130°, 131°) | 3 corners, 2 T-junctions |
| orange | **3 lines**: 1 horizontal, 2 oblique (53°, 127°) | 2 corners |

### Refuse

`refuse` · 1 component · 4 strokes · mean deviation 0.13

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/directional/refuse.svg" width="140" alt="refuse"> | <img src="strokes/refuse_smooth.svg" width="140" alt="refuse"> | <img src="strokes/refuse_components.svg" width="140" alt="refuse"> | <img src="strokes/refuse_strokes.svg" width="140" alt="refuse"> | <img src="strokes/refuse_overlay.svg" width="140" alt="refuse"> |

A diamond whose two upper sides run on and cross below it.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **4 lines**: 4 oblique (45°, 46°, 134°, 135°) | 3 corners, 1 crossing |

### Sights Set

`sights_set` · 1 component · 7 strokes · mean deviation 0.28

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/directional/sights_set.svg" width="140" alt="sights_set"> | <img src="strokes/sights_set_smooth.svg" width="140" alt="sights_set"> | <img src="strokes/sights_set_components.svg" width="140" alt="sights_set"> | <img src="strokes/sights_set_strokes.svg" width="140" alt="sights_set"> | <img src="strokes/sights_set_overlay.svg" width="140" alt="sights_set"> |

An arrow pointing up whose foot is a diamond.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **7 lines**: 1 vertical, 6 oblique (39°, 41°, 45°, 135°, 139°, 141°) | 4 corners, 1 T-junction |

### Dispersion

`dispersion` · 2 components · 3 strokes · mean deviation 0.20

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/directional/dispersion.svg" width="140" alt="dispersion"> | <img src="strokes/dispersion_smooth.svg" width="140" alt="dispersion"> | <img src="strokes/dispersion_components.svg" width="140" alt="dispersion"> | <img src="strokes/dispersion_strokes.svg" width="140" alt="dispersion"> | <img src="strokes/dispersion_overlay.svg" width="140" alt="dispersion"> |

An upside-down T above an arc.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **2 lines**: 1 horizontal, 1 vertical | 1 T-junction |
| orange | **1 arc**: 1 of 99° (r 35) | — |

### Crosshair

`crosshair` · 4 components · 4 strokes · mean deviation 0.18

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/directional/crosshair.svg" width="140" alt="crosshair"> | <img src="strokes/crosshair_smooth.svg" width="140" alt="crosshair"> | <img src="strokes/crosshair_components.svg" width="140" alt="crosshair"> | <img src="strokes/crosshair_strokes.svg" width="140" alt="crosshair"> | <img src="strokes/crosshair_overlay.svg" width="140" alt="crosshair"> |

Four lines in a cross, with an empty centre.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| 2 × (blue, orange) | **1 line**: 1 vertical | — |
| 2 × (green, red) | **1 line**: 1 horizontal | — |

### Projection

`projection` · 1 component · 3 strokes · mean deviation 0.18

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/directional/projection.svg" width="140" alt="projection"> | <img src="strokes/projection_smooth.svg" width="140" alt="projection"> | <img src="strokes/projection_components.svg" width="140" alt="projection"> | <img src="strokes/projection_strokes.svg" width="140" alt="projection"> | <img src="strokes/projection_overlay.svg" width="140" alt="projection"> |

A bracket open at the bottom.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **3 lines**: 1 horizontal, 2 vertical | 2 corners |

### Launch

`launch` · 1 component · 2 strokes · mean deviation 0.68

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/directional/launch.svg" width="140" alt="launch"> | <img src="strokes/launch_smooth.svg" width="140" alt="launch"> | <img src="strokes/launch_components.svg" width="140" alt="launch"> | <img src="strokes/launch_strokes.svg" width="140" alt="launch"> | <img src="strokes/launch_overlay.svg" width="140" alt="launch"> |

Two hollow arcs meeting in a point.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **2 arcs**: 2 of 46° (r 79) | 1 corner |

## Signs — Semi-directional

### Crushing

`crushing` · 1 component · 4 strokes · mean deviation 0.16

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/semi_directional/crushing.svg" width="140" alt="crushing"> | <img src="strokes/crushing_smooth.svg" width="140" alt="crushing"> | <img src="strokes/crushing_components.svg" width="140" alt="crushing"> | <img src="strokes/crushing_strokes.svg" width="140" alt="crushing"> | <img src="strokes/crushing_overlay.svg" width="140" alt="crushing"> |

A broken line shaped like an M.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **4 lines**: 4 oblique (46°, 51°, 129°, 134°) | 3 corners |

### Convergence

`convergence` · 1 component · 3 strokes · mean deviation 0.32

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/semi_directional/convergence.svg" width="140" alt="convergence"> | <img src="strokes/convergence_smooth.svg" width="140" alt="convergence"> | <img src="strokes/convergence_components.svg" width="140" alt="convergence"> | <img src="strokes/convergence_strokes.svg" width="140" alt="convergence"> | <img src="strokes/convergence_overlay.svg" width="140" alt="convergence"> |

A triangle pointing down.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **3 lines**: 1 horizontal, 2 oblique (60°, 120°) | 3 corners |

### Dancing Puppets

`dancing_puppets` · 1 component · 20 strokes · mean deviation 0.25

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/semi_directional/dancing_puppets.svg" width="140" alt="dancing_puppets"> | <img src="strokes/dancing_puppets_smooth.svg" width="140" alt="dancing_puppets"> | <img src="strokes/dancing_puppets_components.svg" width="140" alt="dancing_puppets"> | <img src="strokes/dancing_puppets_strokes.svg" width="140" alt="dancing_puppets"> | <img src="strokes/dancing_puppets_overlay.svg" width="140" alt="dancing_puppets"> |

A ring broken by four small circles, each topped by two arcs, and four diagonal rays.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **4 lines**: 4 oblique (45°, 135°)<br>**12 arcs**: 4 of 62° (r 28), 8 of 39° (r 26)<br>**4 circles**: r 7 | 16 T-junctions |

### Aeriforms Defined

`aeriforms_defined` · 3 components · 3 strokes · mean deviation 0.25

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/semi_directional/aeriforms_defined.svg" width="140" alt="aeriforms_defined"> | <img src="strokes/aeriforms_defined_smooth.svg" width="140" alt="aeriforms_defined"> | <img src="strokes/aeriforms_defined_components.svg" width="140" alt="aeriforms_defined"> | <img src="strokes/aeriforms_defined_strokes.svg" width="140" alt="aeriforms_defined"> | <img src="strokes/aeriforms_defined_overlay.svg" width="140" alt="aeriforms_defined"> |

A shaft between two slanted lines.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **1 line**: 1 vertical | — |
| orange | **1 line**: 1 oblique (110°) | — |
| green | **1 line**: 1 oblique (70°) | — |

### Entwining

`entwining` · 1 component · 7 strokes · mean deviation 0.39

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/semi_directional/entwining.svg" width="140" alt="entwining"> | <img src="strokes/entwining_smooth.svg" width="140" alt="entwining"> | <img src="strokes/entwining_components.svg" width="140" alt="entwining"> | <img src="strokes/entwining_strokes.svg" width="140" alt="entwining"> | <img src="strokes/entwining_overlay.svg" width="140" alt="entwining"> |

Two U shapes joined by a shaft.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **7 lines**: 2 horizontal, 5 vertical | 4 corners, 2 T-junctions |

### Immobility

`immobility` · 3 components · 4 strokes · mean deviation 0.25

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/semi_directional/immobility.svg" width="140" alt="immobility"> | <img src="strokes/immobility_smooth.svg" width="140" alt="immobility"> | <img src="strokes/immobility_components.svg" width="140" alt="immobility"> | <img src="strokes/immobility_strokes.svg" width="140" alt="immobility"> | <img src="strokes/immobility_overlay.svg" width="140" alt="immobility"> |

An upside-down T between two large arcs.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **2 lines**: 1 horizontal, 1 vertical | 1 T-junction |
| 2 × (orange, green) | **1 arc**: 1 of 138° (r 28) | — |

### Glaives

`glaives` · 1 component · 5 strokes · mean deviation 0.34

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/semi_directional/glaives.svg" width="140" alt="glaives"> | <img src="strokes/glaives_smooth.svg" width="140" alt="glaives"> | <img src="strokes/glaives_components.svg" width="140" alt="glaives"> | <img src="strokes/glaives_strokes.svg" width="140" alt="glaives"> | <img src="strokes/glaives_overlay.svg" width="140" alt="glaives"> |

A trident: a shaft and a U-shaped fork.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **3 lines**: 1 vertical, 2 oblique (83°, 97°)<br>**2 arcs**: 2 of 86° (r 13) | 2 smooth joins, 1 T-junction |

### Cooling

`cooling` · 5 components · 5 strokes · mean deviation 0.08

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/semi_directional/cooling.svg" width="140" alt="cooling"> | <img src="strokes/cooling_smooth.svg" width="140" alt="cooling"> | <img src="strokes/cooling_components.svg" width="140" alt="cooling"> | <img src="strokes/cooling_strokes.svg" width="140" alt="cooling"> | <img src="strokes/cooling_overlay.svg" width="140" alt="cooling"> |

A shaft and four dots.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **1 line**: 1 vertical | — |
| 4 × (orange, green, red, purple) | **1 dot** | — |

### Collection

`collection` · 1 component · 3 strokes · mean deviation 0.27

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/semi_directional/collection.svg" width="140" alt="collection"> | <img src="strokes/collection_smooth.svg" width="140" alt="collection"> | <img src="strokes/collection_components.svg" width="140" alt="collection"> | <img src="strokes/collection_strokes.svg" width="140" alt="collection"> | <img src="strokes/collection_overlay.svg" width="140" alt="collection"> |

An hourglass without a base: a bar and two crossed lines.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **3 lines**: 1 horizontal, 2 oblique (50°, 130°) | 2 corners, 1 crossing |

### Expansion

`expansion` · 12 components · 24 strokes · mean deviation 0.17

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/semi_directional/expansion.svg" width="140" alt="expansion"> | <img src="strokes/expansion_smooth.svg" width="140" alt="expansion"> | <img src="strokes/expansion_components.svg" width="140" alt="expansion"> | <img src="strokes/expansion_strokes.svg" width="140" alt="expansion"> | <img src="strokes/expansion_overlay.svg" width="140" alt="expansion"> |

Three nested right angles in each corner.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| 12 × (blue, orange, green, red, purple, teal, ochre, pink, grey, brown, indigo, olive) | **2 lines**: 1 horizontal, 1 vertical | 1 corner |

### Rain

`rain` · 1 component · 16 strokes · mean deviation 0.29

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/semi_directional/rain.svg" width="140" alt="rain"> | <img src="strokes/rain_smooth.svg" width="140" alt="rain"> | <img src="strokes/rain_components.svg" width="140" alt="rain"> | <img src="strokes/rain_strokes.svg" width="140" alt="rain"> | <img src="strokes/rain_overlay.svg" width="140" alt="rain"> |

A square with hollowed sides, with three lines in the middle of each side.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **12 lines**: 6 horizontal, 6 vertical<br>**4 arcs**: 4 of 57° (r 57) | 4 corners, 12 T-junctions |

### Link

`link` · 1 component · 7 strokes · mean deviation 0.43

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/semi_directional/link.svg" width="140" alt="link"> | <img src="strokes/link_smooth.svg" width="140" alt="link"> | <img src="strokes/link_components.svg" width="140" alt="link"> | <img src="strokes/link_strokes.svg" width="140" alt="link"> | <img src="strokes/link_overlay.svg" width="140" alt="link"> |

Two long crossed lines under a bar, each with two parallel teeth.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **7 lines**: 1 horizontal, 6 oblique (42°, 43°, 44°, 136°, 137°, 138°) | 4 corners, 2 T-junctions, 1 crossing |

## Signs — Non-directional

### Stability and Level Planes

`stability_level_planes` · 2 components · 6 strokes · mean deviation 0.28

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/non_directional/stability_level_planes.svg" width="140" alt="stability_level_planes"> | <img src="strokes/stability_level_planes_smooth.svg" width="140" alt="stability_level_planes"> | <img src="strokes/stability_level_planes_components.svg" width="140" alt="stability_level_planes"> | <img src="strokes/stability_level_planes_strokes.svg" width="140" alt="stability_level_planes"> | <img src="strokes/stability_level_planes_overlay.svg" width="140" alt="stability_level_planes"> |

Two parallel waves: arc, line, arc.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| 2 × (blue, orange) | **1 line**: 1 oblique (130°)<br>**2 arcs**: 2 of 40° (r 43) | 2 corners |

### Stretch

`stretch` · 1 component · 3 strokes · mean deviation 0.13

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/non_directional/stretch.svg" width="140" alt="stretch"> | <img src="strokes/stretch_smooth.svg" width="140" alt="stretch"> | <img src="strokes/stretch_components.svg" width="140" alt="stretch"> | <img src="strokes/stretch_strokes.svg" width="140" alt="stretch"> | <img src="strokes/stretch_overlay.svg" width="140" alt="stretch"> |

An omega: one large arc and two feet.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **2 lines**: 2 oblique (45°, 135°)<br>**1 arc**: 1 of 270° (r 40) | 2 corners |

### Coil

`coil` · 1 component · 2 strokes · mean deviation 0.26

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/non_directional/coil.svg" width="140" alt="coil"> | <img src="strokes/coil_smooth.svg" width="140" alt="coil"> | <img src="strokes/coil_components.svg" width="140" alt="coil"> | <img src="strokes/coil_strokes.svg" width="140" alt="coil"> | <img src="strokes/coil_overlay.svg" width="140" alt="coil"> |

Two arcs that cross each other twice.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **2 arcs**: 2 of 83° (r 62) | 2 crossings |

### Holding

`holding` · 4 components · 8 strokes · mean deviation 0.26

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/non_directional/holding.svg" width="140" alt="holding"> | <img src="strokes/holding_smooth.svg" width="140" alt="holding"> | <img src="strokes/holding_components.svg" width="140" alt="holding"> | <img src="strokes/holding_strokes.svg" width="140" alt="holding"> | <img src="strokes/holding_overlay.svg" width="140" alt="holding"> |

Two mirrored S-curves, with a dot on each side.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **1 line**: 1 oblique (120°)<br>**2 arcs**: 1 of 92° (r 35), 1 of 85° (r 14) | 2 smooth joins |
| orange | **1 line**: 1 oblique (60°)<br>**2 arcs**: 1 of 92° (r 35), 1 of 85° (r 14) | 2 smooth joins |
| 2 × (green, red) | **1 dot** | — |

### Pointing

`pointing` · 1 component · 5 strokes · mean deviation 0.43

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/non_directional/pointing.svg" width="140" alt="pointing"> | <img src="strokes/pointing_smooth.svg" width="140" alt="pointing"> | <img src="strokes/pointing_components.svg" width="140" alt="pointing"> | <img src="strokes/pointing_strokes.svg" width="140" alt="pointing"> | <img src="strokes/pointing_overlay.svg" width="140" alt="pointing"> |

A bar ending in two scrolls, crossed by a large chevron.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **3 lines**: 1 horizontal, 2 oblique (58°, 122°)<br>**2 arcs**: 2 of 277° (r 8) | 3 corners, 2 crossings |

### Piercing

`piercing` · 1 component · 5 strokes · mean deviation 0.24

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/non_directional/piercing.svg" width="140" alt="piercing"> | <img src="strokes/piercing_smooth.svg" width="140" alt="piercing"> | <img src="strokes/piercing_components.svg" width="140" alt="piercing"> | <img src="strokes/piercing_strokes.svg" width="140" alt="piercing"> | <img src="strokes/piercing_overlay.svg" width="140" alt="piercing"> |

A shaft through a diamond.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **5 lines**: 1 vertical, 4 oblique (52°, 128°) | 2 corners, 2 T-junctions |

### Selection

`selection` · 1 component · 6 strokes · mean deviation 0.20

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/non_directional/selection.svg" width="140" alt="selection"> | <img src="strokes/selection_smooth.svg" width="140" alt="selection"> | <img src="strokes/selection_components.svg" width="140" alt="selection"> | <img src="strokes/selection_strokes.svg" width="140" alt="selection"> | <img src="strokes/selection_overlay.svg" width="140" alt="selection"> |

A cross reaching out of a square.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **6 lines**: 3 horizontal, 3 vertical | 4 corners, 5 crossings |

### Orb

`orb` · 1 component · 2 strokes · mean deviation 0.17

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/non_directional/orb.svg" width="140" alt="orb"> | <img src="strokes/orb_smooth.svg" width="140" alt="orb"> | <img src="strokes/orb_components.svg" width="140" alt="orb"> | <img src="strokes/orb_strokes.svg" width="140" alt="orb"> | <img src="strokes/orb_overlay.svg" width="140" alt="orb"> |

A shaft through a circle.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **1 line**: 1 vertical<br>**1 circle**: r 30 | 2 crossings |

## Signs — Asymmetric

### Wind (Sign)

`wind_sign` · 1 component · 3 strokes · mean deviation 0.38

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/asymmetric/wind_sign.svg" width="140" alt="wind_sign"> | <img src="strokes/wind_sign_smooth.svg" width="140" alt="wind_sign"> | <img src="strokes/wind_sign_components.svg" width="140" alt="wind_sign"> | <img src="strokes/wind_sign_strokes.svg" width="140" alt="wind_sign"> | <img src="strokes/wind_sign_overlay.svg" width="140" alt="wind_sign"> |

A P-shaped loop: a short line, a large arc and a long tail.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **1 line**: 1 horizontal<br>**2 arcs**: 1 of 263° (r 12), 1 of 55° (r 77) | 2 smooth joins, 1 T-junction |

### Purification (Sign)

`purification_sign` · 1 component · 2 strokes · mean deviation 0.24

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/asymmetric/purification_sign.svg" width="140" alt="purification_sign"> | <img src="strokes/purification_sign_smooth.svg" width="140" alt="purification_sign"> | <img src="strokes/purification_sign_components.svg" width="140" alt="purification_sign"> | <img src="strokes/purification_sign_strokes.svg" width="140" alt="purification_sign"> | <img src="strokes/purification_sign_overlay.svg" width="140" alt="purification_sign"> |

A hook: an arc running into a spiral.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **1 arc**: 1 of 59° (r 57)<br>**1 spiral**: 0.8 turns | 1 smooth join |

## Signs — Unclassified

### Repetition (Sign)

`repetition_sign` · 2 components · 8 strokes · mean deviation 0.16

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/unclassified/repetition_sign.svg" width="140" alt="repetition_sign"> | <img src="strokes/repetition_sign_smooth.svg" width="140" alt="repetition_sign"> | <img src="strokes/repetition_sign_components.svg" width="140" alt="repetition_sign"> | <img src="strokes/repetition_sign_strokes.svg" width="140" alt="repetition_sign"> | <img src="strokes/repetition_sign_overlay.svg" width="140" alt="repetition_sign"> |

Same drawing as the Repetition sigil.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **4 lines**: 4 oblique (45°, 140°)<br>**2 arcs**: 2 of 105° (r 13)<br>**1 circle**: r 28 | 2 smooth joins, 2 T-junctions |
| orange | **1 dot** | — |

### Concealment

`concealment` · 5 components · 16 strokes · mean deviation 0.40

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/unclassified/concealment.svg" width="140" alt="concealment"> | <img src="strokes/concealment_smooth.svg" width="140" alt="concealment"> | <img src="strokes/concealment_components.svg" width="140" alt="concealment"> | <img src="strokes/concealment_strokes.svg" width="140" alt="concealment"> | <img src="strokes/concealment_overlay.svg" width="140" alt="concealment"> |

An eight-pointed star; the four straight branches each carry an almond-shaped eye (two arcs and a dot).

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **4 lines**: 1 horizontal, 1 vertical, 2 oblique (45°, 135°)<br>**8 arcs**: 8 of 105° (r 13) | 8 corners, 4 T-junctions, 1 crossing |
| 4 × (orange, green, red, purple) | **1 dot** | — |

### Reflection

`reflection` · 1 component · 4 strokes · mean deviation 0.30

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/unclassified/reflection.svg" width="140" alt="reflection"> | <img src="strokes/reflection_smooth.svg" width="140" alt="reflection"> | <img src="strokes/reflection_components.svg" width="140" alt="reflection"> | <img src="strokes/reflection_strokes.svg" width="140" alt="reflection"> | <img src="strokes/reflection_overlay.svg" width="140" alt="reflection"> |

A closed hourglass: two bars and two crossed lines.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **4 lines**: 2 horizontal, 2 oblique (60°, 120°) | 4 corners, 1 crossing |

### Windows

`windows` · 1 component · 18 strokes · mean deviation 0.21

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/unclassified/windows.svg" width="140" alt="windows"> | <img src="strokes/windows_smooth.svg" width="140" alt="windows"> | <img src="strokes/windows_components.svg" width="140" alt="windows"> | <img src="strokes/windows_strokes.svg" width="140" alt="windows"> | <img src="strokes/windows_overlay.svg" width="140" alt="windows"> |

Two concentric circles joined by sixteen slanted bars.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **16 lines**: 16 oblique (18°, 40°, 63°, 85°, 108°, 130°, 153°, 175°)<br>**2 circles**: r 24, 40 | 32 T-junctions |

### Gathering

`gathering` · 1 component · 5 strokes · mean deviation 0.30

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/unclassified/gathering.svg" width="140" alt="gathering"> | <img src="strokes/gathering_smooth.svg" width="140" alt="gathering"> | <img src="strokes/gathering_components.svg" width="140" alt="gathering"> | <img src="strokes/gathering_strokes.svg" width="140" alt="gathering"> | <img src="strokes/gathering_overlay.svg" width="140" alt="gathering"> |

A shaft between two chevrons.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **5 lines**: 1 vertical, 4 oblique (43°, 50°, 130°, 137°) | 2 corners |

### Strengthening

`strengthening` · 1 component · 4 strokes · mean deviation 0.37

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/unclassified/strengthening.svg" width="140" alt="strengthening"> | <img src="strokes/strengthening_smooth.svg" width="140" alt="strengthening"> | <img src="strokes/strengthening_components.svg" width="140" alt="strengthening"> | <img src="strokes/strengthening_strokes.svg" width="140" alt="strengthening"> | <img src="strokes/strengthening_overlay.svg" width="140" alt="strengthening"> |

A triangle with a bar across it.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **4 lines**: 2 horizontal, 2 oblique (61°, 119°) | 3 corners, 2 crossings |

### Detection

`detection` · 3 components · 3 strokes · mean deviation 0.34

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/unclassified/detection.svg" width="140" alt="detection"> | <img src="strokes/detection_smooth.svg" width="140" alt="detection"> | <img src="strokes/detection_components.svg" width="140" alt="detection"> | <img src="strokes/detection_strokes.svg" width="140" alt="detection"> | <img src="strokes/detection_overlay.svg" width="140" alt="detection"> |

Three vertical lines of increasing length.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| 3 × (blue, orange, green) | **1 line**: 1 vertical | — |

### Solidification

`solidification` · 1 component · 3 strokes · mean deviation 0.15

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/unclassified/solidification.svg" width="140" alt="solidification"> | <img src="strokes/solidification_smooth.svg" width="140" alt="solidification"> | <img src="strokes/solidification_components.svg" width="140" alt="solidification"> | <img src="strokes/solidification_strokes.svg" width="140" alt="solidification"> | <img src="strokes/solidification_overlay.svg" width="140" alt="solidification"> |

Two circles joined by a line.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **1 line**: 1 vertical<br>**2 circles**: r 12 | 2 T-junctions |

### Binding

`binding` · 2 components · 2 strokes · mean deviation 0.14

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/unclassified/binding.svg" width="140" alt="binding"> | <img src="strokes/binding_smooth.svg" width="140" alt="binding"> | <img src="strokes/binding_components.svg" width="140" alt="binding"> | <img src="strokes/binding_strokes.svg" width="140" alt="binding"> | <img src="strokes/binding_overlay.svg" width="140" alt="binding"> |

Two arcs, one above the other.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **1 arc**: 1 of 110° (r 48) | — |
| orange | **1 arc**: 1 of 141° (r 18) | — |

### Envelopment

`envelopment` · 1 component · 3 strokes · mean deviation 0.23

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/unclassified/envelopment.svg" width="140" alt="envelopment"> | <img src="strokes/envelopment_smooth.svg" width="140" alt="envelopment"> | <img src="strokes/envelopment_components.svg" width="140" alt="envelopment"> | <img src="strokes/envelopment_strokes.svg" width="140" alt="envelopment"> | <img src="strokes/envelopment_overlay.svg" width="140" alt="envelopment"> |

A shaft with a barb at each end, in point symmetry.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **3 lines**: 1 vertical, 2 oblique (135°) | 2 corners |

### Mimicry

`mimicry` · 1 component · 7 strokes · mean deviation 0.29

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/unclassified/mimicry.svg" width="140" alt="mimicry"> | <img src="strokes/mimicry_smooth.svg" width="140" alt="mimicry"> | <img src="strokes/mimicry_components.svg" width="140" alt="mimicry"> | <img src="strokes/mimicry_strokes.svg" width="140" alt="mimicry"> | <img src="strokes/mimicry_overlay.svg" width="140" alt="mimicry"> |

A shaft running through a C-shaped loop, a circle and two arcs.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **3 lines**: 2 horizontal, 1 vertical<br>**3 arcs**: 1 of 186° (r 7), 2 of 73° (r 17)<br>**1 circle**: r 8 | 2 smooth joins, 1 T-junction, 4 crossings |

### Diamond

`diamond` · 1 component · 4 strokes · mean deviation 0.22

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/unclassified/diamond.svg" width="140" alt="diamond"> | <img src="strokes/diamond_smooth.svg" width="140" alt="diamond"> | <img src="strokes/diamond_components.svg" width="140" alt="diamond"> | <img src="strokes/diamond_strokes.svg" width="140" alt="diamond"> | <img src="strokes/diamond_overlay.svg" width="140" alt="diamond"> |

A diamond.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **4 lines**: 4 oblique (57°, 123°) | 4 corners |

### Stillness

`stillness` · 1 component · 12 strokes · mean deviation 0.22

| Original | Smoothed | Components | Strokes | Overlay |
| :---: | :---: | :---: | :---: | :---: |
| <img src="signs/unclassified/stillness.svg" width="140" alt="stillness"> | <img src="strokes/stillness_smooth.svg" width="140" alt="stillness"> | <img src="strokes/stillness_components.svg" width="140" alt="stillness"> | <img src="strokes/stillness_strokes.svg" width="140" alt="stillness"> | <img src="strokes/stillness_overlay.svg" width="140" alt="stillness"> |

A shaft, a bar, and two round-cornered U shapes back to back.

| Component | Strokes | Junctions |
| :--- | :--- | :--- |
| blue | **8 lines**: 3 horizontal, 5 vertical<br>**4 arcs**: 4 of 93° (r 13) | 8 smooth joins, 3 crossings |
