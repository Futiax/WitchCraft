//! What commands can check on each stand.

use super::nbt::map;
use super::stands::{floating, still, Stand, Stands};
use super::DETECTOR;

const MIDDLE: &str = "8.5,1,8.5";

/// A condition: such an entity is there.
fn by(kind: &str, place: &str, reach: impl Into<f64>, more: &str) -> String {
    let more = if more.is_empty() { String::new() } else { format!(",{more}") };
    format!("positioned <<{place}>> if entity @e[type={kind},distance=..{}{more}]", reach.into())
}

fn has(effect: &str) -> String {
    format!(r#"nbt={{active_effects:[{{id:"minecraft:{effect}"}}]}}"#)
}

fn item(kind: &str) -> String {
    format!(r#"nbt={{Item:{{id:"minecraft:{kind}"}}}}"#)
}

fn block(at: &str, what: &str) -> String {
    format!("if block <{at}> minecraft:{what}")
}

fn no_block(at: &str, what: &str) -> String {
    format!("unless block <{at}> minecraft:{what}")
}

fn lit(at: &str) -> String {
    format!("if block <{at}> {DETECTOR}[powered=true]")
}

/// Gone from there, or not as healthy as before.
fn gone(kind: &str, place: &str, reach: impl Into<f64>, more: &str) -> String {
    by(kind, place, reach, more).replacen("if entity", "unless entity", 1)
}

fn grown(stand: &mut Stand) {
    stand.count("young", "5,1,5", "11,1,11", "minecraft:wheat[age=0]").see("the wheat grows", "if {young} matches ..3");
}

fn glows(stand: &mut Stand) {
    stand.see("the pig glows", &by("pig", MIDDLE, 5, &has("glowing"))).see("the cow glows", &by("cow", MIDDLE, 5, &has("glowing")));
}

fn shines(stand: &mut Stand, what: &str) {
    stand.count("lights", "0,1,0", "16,14,16", "minecraft:light").see(what, "if {lights} matches 1..");
}

pub fn all(s: &mut Stands) {
    const UNHURT: &str = "nbt={Health:10.0f}";
    const HURT: &str = "nbt=!{Health:10.0f}";
    for (name, sides) in [("closed_box", &["5,1,8", "11,1,8", "8,1,5", "8,1,11"][..]), ("open_box", &["11,1,8", "8,1,5", "8,1,11"])] {
        for side in sides {
            s.get(name).never("the whirlwind went through the glass", &lit(side));
        }
    }
    s.get("closed_box").item("feather", 1, 7.5, 1.1, 7.5, vec![]).see("the whirlwind takes the feather", &format!("if {{t}} matches 40.. {}", gone("item", "7.5,1.1,7.5", 0.7, ""))).measure(600, 200);
    s.get("open_box").see("the whirlwind comes out", &lit("5,1,8")).measure(600, 200);
    for at in ["8,3,8", "8,5,8"] {
        s.get("detectors").see(&format!("detector at {at}"), &lit(at));
    }
    s.get("detectors").measure(600, 0);
    s.get("conditions").see("water without fire", &lit("11,1,8")).see("steam", &lit("8,1,8")).see("fire without water", &lit("5,1,8")).measure(600, 0);
    s.get("wind").see("the door opens", &block("10,1,8", "oak_door[open=true]")).see("the gate opens", &block("6,1,8", "oak_fence_gate[open=true]")).see("the snow leaves", &block("9,1,9", "air"))
        .see("the leaves leave", &block("7,1,9", "air")).never("the iron trapdoor opened", &block("8,1,10", "iron_trapdoor[open=true]")).measure(600, 100);
    s.get("smoke").see("the salmon is smoked", &by("item", "8.5,1.3,10", 3, &item("cooked_salmon"))).measure_partly(1200, 0);
    s.get("mud").count("mud", "0,0,0", "16,0,16", "minecraft:mud").see("the ground turns to mud", "if {mud} matches 3..").see("the sponge fills", &block("10,1,8", "wet_sponge"))
        .see("the dried ghast wakes up", &no_block("6,1,8", "dried_ghast[hydration=0]")).measure(2400, 0);
    s.get("cloud").see("the cloud forms", "if block <8,3,8> witch_atelier:cloud").at(160, "summon pig <<8.5,14,8.5>> {NoAI:0b}").see("it holds a pig", &by("pig", "8.5,4,8.5", 0.9, "nbt={OnGround:1b}"))
        .never("the pig was hurt", &by("pig", MIDDLE, 14, HURT)).measure(600, 260);
    s.get("undead").see("the zombie burns", &gone("zombie", "10.5,1,8.5", 1, "nbt={Health:20.0f}")).see("the skeleton burns", &gone("skeleton", "6.5,1,8.5", 1, "nbt={Health:20.0f}"))
        .value("helmet", r#"execute positioned <<8.5,1,10.5>> run data get entity @e[type=zombie,distance=..1,limit=1] equipment.head.components."minecraft:damage""#)
        .see("the helmet wears out", "if {helmet} matches 1..").measure(600, 0);
    s.get("lightning").see("the pig changes", &by("zombified_piglin", MIDDLE, 6, "")).see("the villager changes", &by("witch", MIDDLE, 6, ""))
        .see("the creeper is charged", &by("creeper", MIDDLE, 6, "nbt={powered:1b}")).see("iron comes closer", &by("item", MIDDLE, 2.5, &item("iron_ingot")))
        .never("gold came closer", &by("item", MIDDLE, 2.5, &item("gold_ingot"))).measure(600, 200);
    s.get("sand").see("stone is worn", &block("9,1,8", "cobblestone")).see("bricks crack", &block("7,1,8", "cracked_stone_bricks")).see("moss goes", &block("8,1,9", "cobblestone")).measure(2400, 0);
    for kind in ["smooth_stone", "sandstone", "dirt"] {
        s.get("mixed_ground").count(kind, "4,1,4", "12,8,12", &format!("minecraft:{kind}")).see(&format!("{kind} in the wall"), &format!("if {{{kind}}} matches 1.."));
    }
    s.get("mixed_ground").measure(600, 0);
    for name in ["sand_clouds", "heavy_water"] {
        let speed = |at: &str| format!("execute positioned <<{at}>> run attribute @e[type=cow,distance=..2,limit=1,sort=nearest] minecraft:movement_speed get 10000");
        s.get(name).entity("cow", 4.5, 1, 8.5, still()).entity("cow", 12.5, 1, 8.5, still()).value("plain", &speed("4.5,1,8.5")).value("gathered", &speed("12.5,1,8.5"))
            .see("slowed down much more with Gathering", &format!("if {{gathered}} < {{plain!}} {}", by("cow", "12.5,1,8.5", 2, ""))).measure(600, 0);
    }
    s.get("gathering").see("the pillar with Gathering", &block("12,4,8", "sandstone")).never("sandstone without Gathering", &block("4,1,8", "sandstone")).measure(600, 200);
    s.get("binding").see("sand is packed to stand without Binding", &block("4,4,8", "sandstone")).see("bound, it stands as it is", &block("12,4,8", "sand"))
        .at(120, r#"summon falling_block <<8.5,12,13.5>> {BlockState:{id:"minecraft:gravel"},Time:1}"#).count("gravel", "7,3,12", "9,14,14", "minecraft:gravel")
        .see("gravel sticks in bound water", "if {gravel} matches 1..").measure(600, 300);
    s.get("envelopment").see("fire around the cow burns the pig next to it", &gone("pig", "6.1,1,8.5", 1, UNHURT)).see("water runs down the side of the stone", &lit("10,2,8"))
        .never("the cow was burnt", &by("cow", "4.5,1,8.5", 1.5, HURT)).measure(600, 200);
    s.get("rain_cloud").count("mud", "9,0,0", "16,0,16", "minecraft:mud").count("other", "0,0,0", "7,0,16", "minecraft:mud").see("mud under the cloud with Gathering", "if {mud} matches 1..")
        .never("mud under the other cloud", "if {other} matches 1..").measure(1200, 400);
    s.get("deep_snow").count("deep", "9,1,0", "16,1,16", "minecraft:snow[layers=4]").count("other", "0,1,0", "7,1,16", "minecraft:snow[layers=4]").see("deep snow with Gathering", "if {deep} matches 1..")
        .never("snow as deep without it", "if {other} matches 1..").measure(2400, 0);
    s.get("steam").entity("cow", 8.5, 1, 8.5, [floating(), still()].concat()).see("steam lifts", &by("cow", MIDDLE, 4, &has("levitation"))).never("steam burnt the cow", &by("cow", MIDDLE, 4, HURT)).measure(600, 200);
    s.get("blaze").count("fire", "10,1,4", "15,6,12", "minecraft:fire").see("the hay catches fire", "if {fire} matches 1..").measure_partly(1200, 0);
    s.get("ice_wall").see("ice in between", &block("8,1,8", "packed_ice")).at(300, "setblock <6,0,8> minecraft:air").at(310, "setblock <6,0,8> minecraft:smooth_stone")
        .see("it goes away with the spell", &format!("if {{t}} matches 301.. {}", no_block("8,1,8", "packed_ice"))).measure(600, 0);
    s.get("pond").see("the cow in the water is struck", &by("cow", "3.5,0.2,8.5", 2, HURT)).never("the cow on dry land was struck", &by("cow", "3.5,1,13.5", 2, HURT)).measure(600, 200);
    s.get("conduction").see("the candle at the end of the copper lights up", &block("9,1,15", "candle[lit=true]")).never("the candle at the end of the iron was lit", &block("7,1,15", "candle[lit=true]"))
        .measure(1200, 600);

    // ---- Symbols and known spells
    let cooked = by("item", "8.5,1.3,10", 3, &item("cooked_porkchop"));
    for name in ["element_fire", "spell_ring_of_fire"] {
        s.get(name).see("the candle lights up", &block("6,1,8", "candle[lit=true]")).see("the pork chop cooks", &cooked);
    }
    s.get("element_fire").see("the snow melts", &no_block("10,1,8", "snow")).measure(1200, 0);
    s.get("spell_ring_of_fire").measure(1200, 0);
    s.get("spell_snugstone").see("the snow melts", &no_block("10,1,8", "snow")).never("the candle was lit", &block("6,1,8", "candle[lit=true]")).never("the pork chop cooked", &cooked).measure(1200, 400);
    s.get("element_water").see("the candle goes out", &block("6,1,8", "candle[lit=false]")).see("the cauldron fills", &block("10,1,8", "water_cauldron"))
        .see("the farmland gets wet", &block("8,0,10", "farmland[moisture=7]")).measure(2400, 0);
    s.get("element_wind").see("the pig is pushed", &gone("pig", "9.5,1,8.5", 1.5, "")).see("the leaves fly off", &block("6,1,8", "air")).see("the candle goes out", &block("8,1,10", "candle[lit=false]")).measure(600, 0);
    for name in ["element_light", "element_flickering_light"] {
        glows(s.get(name));
        shines(s.get(name), "light");
    }
    s.get("element_light").measure(600, 0);
    s.get("element_flickering_light").measure_partly(600, 0);
    s.get("element_freezing").count("water", "9,0,6", "11,0,10", "minecraft:water").see("the water freezes", "if {water} matches ..10").see("the candle goes out", &block("6,1,8", "candle[lit=false]"))
        .count("snow", "0,1,0", "16,1,16", "minecraft:snow").see("snow settles", "if {snow} matches 1..").measure(1200, 0);
    let piece = |name: &str| map! {"id": format!("minecraft:iron_{name}"), "count": 1};
    let suit = map! {"equipment": map!{"head": piece("helmet"), "chest": piece("chestplate"), "legs": piece("leggings"), "feet": piece("boots")}};
    s.get("element_lightning").entity("husk", 7.5, 1, 9.5, still()).entity("husk", 9.5, 1, 9.5, [suit, still()].concat()).see("it hurts", &gone("husk", "7.5,1,9.5", 0.8, "nbt={Health:20.0f}"))
        .never("it went through a full suit of metal", &gone("husk", "9.5,1,9.5", 0.8, "nbt={Health:20.0f}")).measure(600, 200);
    for name in ["element_purification", "spell_purify"] {
        s.get(name).see("moss leaves", &block("6,1,8", "cobblestone")).see("vermin leaves", &block("10,1,8", "stone")).see("the potatoes become good", &by("item", MIDDLE, 6, &item("potato")))
            .never("the diamond changed", &gone("item", MIDDLE, 8, &item("diamond")));
    }
    s.get("element_purification").measure(1200, 200);
    s.get("spell_purify").see("the rotten flesh is moved away", &gone("item", "7.5,1.2,9.5", 1, &item("rotten_flesh"))).measure(1200, 200);
    for name in ["element_aeriforms", "spell_bubble_carriage"] {
        s.get(name).count("water", "7,1,7", "9,2,9", "minecraft:water").see("no water over the seal", "if {t} matches 60.. if {water} matches 0").measure(600, 0);
    }
    for name in ["element_wind_underfoot", "element_undulation", "spell_rising_platform", "spell_sylph_shoes", "element_selection"] {
        // It walks around
        for tick in [60, 120, 240, 360] {
            s.get(name).at(tick, "tp @e[type=pig,distance=..20,limit=1,sort=nearest] <<8.5,1,8.5>>");
        }
        s.get(name).see("the pig is lifted", &by("pig", "8.5,5.2,8.5", 3.5, "")).measure(600, 0);
    }
    s.get("element_whorling_wind").see("the feather goes around", &by("item", "10.5,1.2,8.5", 1.5, &item("feather"))).measure_partly(600, 0);
    s.get("element_sand").see("the pig is slowed down", &by("pig", MIDDLE, 4, &has("slowness"))).measure(600, 0);
    s.get("element_billow").see("the candle goes out", &block("9,1,9", "candle[lit=false]")).measure(600, 0);
    s.get("element_sword").see("it hurts", &gone("pig", "8.5,1,7.5", 1, UNHURT)).see("the cobweb is cut", &block("9,1,8", "air")).count("ripe", "6,1,7", "10,1,10", "minecraft:wheat[age=7]")
        .see("the wheat is reaped", "if {ripe} matches 0").measure(600, 0);
    s.get("element_guidance").see("the cows go where the sign points", &by("cow", "8.5,1,14.5", 3, "")).measure_partly(1200, 0);
    s.get("element_calling").value("cows", "execute positioned <<8.5,1,8.5>> if entity @e[type=cow,distance=..4.5]").see("the four cows come", "if {cows} matches 4..").measure(2400, 0);
    s.get("element_bridging").see("the bridge gets to the other side", &block("8,4,5", "glass")).count("astray", "0,4,0", "5,4,16", "minecraft:glass").never("the bridge is not straight", "if {astray} matches 1..")
        .measure(600, 100);
    s.get("element_doorways").at(60, "tp @e[type=chicken,distance=..20,limit=1,sort=nearest] <<4.5,1,8.5>>").see("the chicken comes out of the other door", &by("chicken", "12.5,1,8.5", 2, "")).measure(600, 0);
    for name in ["element_flower", "element_flower_water_dragon", "element_flower_light", "element_flower_water_rose"] {
        grown(s.get(name));
        if name.contains("water") {
            s.get(name).count("wet", "5,0,5", "11,0,11", "minecraft:farmland[moisture=7]").see("the farmland gets wet", "if {wet} matches 1..");
        }
        if name.contains("light") {
            shines(s.get(name), "light");
        }
        s.get(name).measure_partly(2400, 0);
    }
    for name in ["element_repetition", "spell_repetition"] {
        s.get(name).value("damage", &format!(r#"execute positioned <<8.5,1.2,8.5>> run data get entity @e[type=item,distance=..3,limit=1,{}] Item.components."minecraft:damage""#, item("iron_sword")))
            .see("the sword mends", "if {damage} matches 1..199").measure_partly(1200, 0);
    }
    for name in ["element_concealment", "spell_borrowshade"] {
        s.get(name).see("the pig disappears", &by("pig", MIDDLE, 4, &has("invisibility")));
    }
    s.get("element_concealment").see("the cow disappears", &by("cow", MIDDLE, 4, &has("invisibility"))).measure(600, 0);
    s.get("spell_borrowshade").measure(600, 0);
    for name in ["spell_light_beacon", "spell_wall_floatglow_lamp", "spell_floatglow_lamp", "spell_light_tracer", "spell_glowstone_path"] {
        shines(s.get(name), "it sheds light");
        s.get(name).measure_partly(600, 0);
    }
    s.get("spell_wall_breaker").see("the stone becomes gravel", &block("8,0,8", "gravel")).see("the gravel stays there", &format!("if {{t}} matches 60.. {}", block("8,0,8", "gravel"))).measure(600, 0);
    s.get("spell_bed_of_sand").count("bed", "1,1,1", "15,5,15", "witch_atelier:dust_cloud").see("a large bed", "if {bed} matches 300..")
        .count("sand", "1,1,1", "15,5,15", "witch_atelier:dust_cloud[matter=sand]").see("sand in it", "if {sand} matches 100..").see("the pig lies on it", &by("pig", "8.5,4.6,8.5", 0.5, ""))
        .at(200, "setblock <10,1,8> minecraft:air").see("it takes its shape again", "if {t} matches 215.. if block <10,1,8> witch_atelier:dust_cloud")
        .never("the ground was dug", &no_block("7,0,7", "sand")).never("gravel", &block("7,0,7", "gravel")).measure(600, 300);
    for kind in ["iron_ingot", "stick", "string"] {
        s.get("spell_integration").see(kind, &by("item", MIDDLE, 5, &item(kind)));
    }
    s.get("spell_integration").see("no sword is left", &format!("if {{t}} matches 60.. {}", gone("item", MIDDLE, 5, &item("iron_sword")))).measure(600, 0);
    for name in ["spell_grasping_wind", "spell_grasping_wind_slanted", "spell_billow_cluster"] {
        let stand = s.get(name).value("items", "execute positioned <<8.5,1.5,8.5>> if entity @e[type=item,distance=..1.5]").see("the four items come", "if {items} matches 4..");
        if name == "spell_billow_cluster" { stand.measure(600, 0) } else { stand.measure_partly(600, 0) }
    }
    s.get("spell_skysoaring").see("the pig is pushed to the buttons", &by("pig", "8.5,1,3", 3.5, "")).measure(600, 0);
    s.get("spell_flying_puppet").value("items", "execute positioned <<8.5,4.2,8.5>> if entity @e[type=item,distance=..2.5]").see("the four items take off", "if {items} matches 4..").measure_partly(600, 0);
    s.get("spell_rainflinger").see("the pig is pushed", &gone("pig", "9.5,1,9.5", 1.5, "")).see("the snow melts", &no_block("10,1,8", "snow")).never("the candle was lit", &block("6,1,8", "candle[lit=true]"))
        .measure(1200, 200);
    for (name, wanted) in [("spell_expansion", "101.."), ("spell_reduction", "1..99")] {
        s.get(name).value("size", "execute positioned <<8.5,1,8.5>> run attribute @e[type=pig,distance=..4,limit=1] minecraft:scale get 100")
            .see("the pig changes size", &format!("if {{size}} matches {wanted}")).measure(600, 0);
    }
    s.get("spell_magic_cookpot").value("damage", r#"data get block <8,0,8> Items[0].components."minecraft:damage""#).see("the sword mends", "if {damage} matches 1..199").measure(1200, 0);
}
