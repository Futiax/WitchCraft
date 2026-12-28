# Serpent's Bed of Sand: what it says about nested and linked seals

The only spell of the manga made of three other known spells, so the best witness of how seals work together.
Nothing here is in the game yet: the rules at the end are proposals.

Sources: chapter 7 of the manga; the [spell's page](https://witchhatatelier.telepedia.net/wiki/Serpent%27s_Bed_of_Sand),
[Magic](https://witchhatatelier.telepedia.net/wiki/Magic), [Billow Cluster](https://witchhatatelier.telepedia.net/wiki/Billow_Cluster),
[Repetition Seal](https://witchhatatelier.telepedia.net/wiki/Repetition_Seal) and
[Translated Texts](https://witchhatatelier.telepedia.net/wiki/Writing/Translated_Texts) on the Independent Witch Hat Atelier Wiki.

## Three drawings that do not agree

| | Billow and its 4 Collections | 4 Wall Breakers | Strokes between seals |
|---|---|---|---|
| **A.** Labelled sketch, ch. 7 p. 17 | directly in the middle ring | in the middle ring, between the Collections | none |
| **B.** Another panel of the manga | in a ring of their own, on what looks like a separate sheet | around that sheet, each on what looks like a separate disc | none that can be told from the edges of the sheet |
| **C.** Redraw by the wiki | in a ring of their own | around it | from the centre to each Wall Breaker, and on to the middle ring |

All three agree on the rest: an outer band with 4 Repetition, 4 Convergence and 8 Columns, and everything else inside a second ring.

- C is a fan's reading of B. The corners of the sheet reach towards the discs, which may be where the strokes come from. This is a guess.
- The mod draws a fourth version: a single ring, no strokes, and the Wall Breakers at the top, right, bottom and left instead of on the diagonals.
- Our own drawing in `reference/sorts` had the inner strokes of C but not the outer ones. It now has both.

**Open question, asked to the community: which one is right, and are the strokes in the manga at all?**

## What each part does

| Part | Role | How sure |
|---|---|---|
| Wall Breaker ×4 | crushes the ground into fine sand | stated |
| Collection ×4 | draws that sand to the middle | stated |
| Billow | makes a cloud out of whatever is brought to it: it has no matter of its own | stated |
| Convergence ×4 | makes the loose sand hard and compact enough to lie on | said by the apprentices |
| Repetition ×4 | the cloud takes its shape again after any change | stated |
| Columns ×8 | unknown: no jet is seen | open |

Two more hints:

- **The first attempt.** Agott's discarded seal has the Billow, 4 Collections, 4 Columns and 4 signs like a `#`, in one ring. No Wall Breaker, no
  Repetition. Per the wiki, two things were still missing: the right matter, then something to hold the cloud together. Each was solved by
  adding a whole spell, not by changing a sign.
- **It is a chain, not a sum.** Side by side, the three spells would give a hole, an empty cloud and a repaired floor. The bed only exists because each
  one works on what the one before it made.

## What the canon says about seals together

| | Rule | Source |
|---|---|---|
| 1 | A ring within the seal gives the main spell more effects, or more strength | textbook, anime ep. 12 |
| 2 | The inner seal waits for the outer ring, even when its own is closed | wiki, seen in several spells |
| 3 | It works across separate objects | wiki; drawing B seems to show it |
| 4 | Linked seals that are alike get stronger, more than one large seal in the same space | ch. 10 p. 16, Raincleaver |
| 5 | Linked seals that differ combine their effects | wiki: Sealchair; Water Cage, where a small seal probably pulls the target into the large one |

## What the mod does today

Measured with the engine of 0.2.47.

**Reading is fine.** Drawings A, B and C, laid out by a script with clean symbols, are all read without a mistake: 4 Wall Breakers and 1 Billow with the
right signs. With the strokes of C, the Wall Breakers count as 4 linked seals and go from power 1.8 to 4.2. In A, the Billow takes the size of the middle ring: power 4.3 instead of 1.7.

**The effect is not.** The spell of the mod, drawn on 5 layers of stone:

| Time | What happens |
|---|---|
| start | 24 blocks of stone become gravel, on 3 layers |
| 1 tick later | the Billow is gone |
| 2 ticks later | all five seals are gone, and nothing is left but gravel |

1. **The spell erases itself.** Crushing wipes the ink on the blocks it crushes, and the seal is drawn on them. So the cloud never had a chance. On the
   sand of the test stand, nothing is left either.
2. **Nobody hands anything over.** The Billow makes its own cloud, and does not know that there is sand. Collection only draws items.
3. **The outer signs go to each seal.** All five get the 8 Columns, 4 Convergences and 4 Repetitions. That turns the Billow into a jet, as Columns decide on
   the form of a cloud.
4. **Repetition brings back broken blocks**, not the shape of what the spell made. On each Wall Breaker, it would even undo the crushing.
5. **Links only count for the same element.** The stroke between a Wall Breaker and the Billow does nothing.

## Proposed rules

They hold for A, B and C alike, as nesting alone is enough. The answer about the strokes only decides whether rule 4 is needed for this spell.

1. **One closed outer ring, one spell.** The seals inside start and stop together, and never erase each other's ink nor their own.
2. **Matter is handed over.** A seal with Collection takes what its partners make, before it reaches the world. With no partner, it takes what lies around. A sigil
   without matter of its own, like Billow, takes that of what it gets: sand gives a cloud of sand, water one of mist.
3. **Outer signs act on the result.** The signs of a ring without a sigil apply once, to what comes out of the whole, not to each seal. Here: Convergence packs the
   cloud, Repetition gives it its shape back, Columns hold it up evenly.
4. **A stroke does what nesting does, without a common ring.** Alike: stronger, as today. Different: they hand over their matter, as in rule 2.
5. **Repetition restores the result.** What the spell made returns to its first shape. What it used up stays used.

The ground is still only measured, not dug, as already decided: the bed takes its mix of sand from what lies under the Wall Breakers, at the density of a
cloud, twice that with Convergence.

### Checked against the other combined seals

| Spell | Rules | Fits? |
|---|---|---|
| Vapor Bubble | 2, 3 | yes: the inner seal makes the water, the outer ring shapes it |
| Remote Cloak | 1 | yes: independent effects under one ring |
| Water Cage | 4 | yes, if the pull is what is handed over |
| Raincleaver | 4 | yes: alike, so stronger |
| Mirror Cloak | none | overlaid seals: not covered |
| Pouch Guidance | none | the inner seals seem to name a target, not to make anything: not covered |

### Still open

- Which drawing is right, and whether the strokes exist.
- What the Columns are for. "Hold it up evenly" is a guess, from their being balanced and no jet being seen.
- Whether separate sheets laid together (drawing B) should make one seal in the game.
