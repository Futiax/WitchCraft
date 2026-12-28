# Serpent's Bed of Sand: what it says about nested and linked seals

The only spell of the manga made of three other known spells, so the best witness of how seals work together.
The rules at the end are in the game since 0.2.49. What they do not cover yet is said there.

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
- The mod used to draw a fourth version: a single ring, and the Wall Breakers at the top, right, bottom and left. Since 0.2.49 it draws C.
- Our own drawing in `reference/sorts` had the inner strokes of C but not the outer ones. It now has both.

**Asked to the community: which one is right, and are the strokes in the manga at all?** One answer so far: C, because the wiki checks a lot of things before it
uploads anything. The mod follows it, though nobody is sure. The mod reads A and B as the same spell.

The same answer gives a hypothesis on why this seal both nests and links, which is rare: *linking makes seals produce at the same time, nesting adds properties to
a seal*. Mixing both would be like drawing a Repetition Seal for each single seal, then linking those.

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

## What the mod did before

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

## Rules

They hold for A, B and C alike, as nesting alone is enough.

1. **A spell has an inventory of grains.** Seals that an outer ring holds together, or that strokes link, share it. A block is 4096 grains.
2. **The one that places decides, the one that takes out follows.** When a seal that takes matter out (a Wall Breaker) works with one that makes something, it takes
   out no more than what the other needs. Alone, it crushes everything it reaches, as before.
3. **Collection receives.** A sigil without matter of its own, like Billow, is made of what it gets, in the shares of the ground. Without anything to take, there is no cloud.
4. **Outer signs act on the result.** The signs of a ring without a sigil go to the seal that receives, not to those that give. Convergence packs the cloud, from 64
   to 128 grains per block; Repetition gives it its shape back; Columns hold it up, without a jet.
5. **A stroke does what nesting does, without a common ring.** Alike: stronger, as before. Different: they hand over their matter.
6. **They live and die together.** If one is broken, the others stop and are read again.

For the bed: about 30 blocks of cloud at 128 grains each, so 3,700 grains, less than one block. The Wall Breakers reach 24 blocks, 98,000 grains. Each block gives
a few percent of itself, the surface first, so none is dug and the ink on them stays. Only when something needs whole blocks are some removed, the deepest first, never under the drawing.

### Another reading of rule 4

In the hypothesis above, each seal gets the outer signs, Wall Breakers included. The mod gives them to the Billow only. For this spell the difference should not show,
as the Wall Breakers dig nothing here that Repetition could bring back. Another spell that nests and links would be needed to tell.

### Not covered yet

- Only Billow with Collection receives. Water to mist, and other sigils, still follow the old rules.
- Only a crushing seal of Earth, Sand or Ice gives.

### Checked against the other combined seals

| Spell | Rules | Fits? |
|---|---|---|
| Vapor Bubble | 3, 4 | yes, once water can be handed over: the inner seal makes it, the outer ring shapes it |
| Remote Cloak | 6 | yes: independent effects under one ring |
| Water Cage | 5 | yes, if the pull is what is handed over |
| Raincleaver | 5 | yes: alike, so stronger |
| Mirror Cloak | none | overlaid seals: not covered |
| Pouch Guidance | none | the inner seals seem to name a target, not to make anything: not covered |

### Still open

- Whether the strokes exist in the manga. The mod follows the wiki.
- What the Columns are for. "Hold it up evenly" is a guess, from their being balanced and no jet being seen.
- Whether separate sheets laid together (drawing B) should make one seal in the game.
