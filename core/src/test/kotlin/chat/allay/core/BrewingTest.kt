package chat.allay.core

import chat.allay.core.tools.Brewing
import chat.allay.core.tools.Brewing.Bottle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BrewingTest {
  /** A recipe file as 26.3 ships it. */
  private fun recipe(from: String, potion: String, reagent: String, to: String, made: String) = """
    {"type": "minecraft:brewing",
     "input": {"item": "minecraft:$from", "potion_contents": {"potions": "minecraft:$potion"}},
     "output": {"components": {"minecraft:potion_contents": {"potion": "minecraft:$made"}}, "id": "minecraft:$to"},
     "reagent": {"item": "minecraft:$reagent"}}
  """

  private val brews = listOf(
    recipe("potion", "water", "nether_wart", "potion", "awkward"),
    recipe("potion", "water", "redstone", "potion", "mundane"),
    recipe("potion", "awkward", "golden_carrot", "potion", "night_vision"),
    recipe("potion", "night_vision", "redstone", "potion", "long_night_vision"),
    recipe("potion", "night_vision", "fermented_spider_eye", "potion", "invisibility"),
    recipe("potion", "night_vision", "gunpowder", "splash_potion", "night_vision"),
    recipe("splash_potion", "night_vision", "dragon_breath", "lingering_potion", "night_vision"),
  ).flatMap(Brewing::parse)

  @Test fun `a recipe file becomes one brew`() {
    assertEquals(
      listOf(Brewing.Brew(Bottle("potion", "awkward"), "golden_carrot", Bottle("potion", "night_vision"))),
      Brewing.parse(recipe("potion", "awkward", "golden_carrot", "potion", "night_vision")),
    )
  }

  @Test fun `other recipes and broken files give nothing`() {
    assertEquals(emptyList(), Brewing.parse("""{"type": "minecraft:crafting_shaped"}"""))
    assertEquals(emptyList(), Brewing.parse("not json"))
  }

  @Test fun `the chain starts from a water bottle`() {
    val chain = Brewing.chain(brews, Bottle("potion", "long_night_vision"))!!
    assertEquals(listOf("nether_wart", "golden_carrot", "redstone"), chain.map { it.reagent })
  }

  @Test fun `forms come from gunpowder and dragon's breath`() {
    val chain = Brewing.chain(brews, Bottle("lingering_potion", "night_vision"))!!
    assertEquals(listOf("nether_wart", "golden_carrot", "gunpowder", "dragon_breath"), chain.map { it.reagent })
  }

  @Test fun `the bottle turns last, even when another way is as short`() {
    val wateryFirst = brews + listOf(
      recipe("potion", "water", "gunpowder", "splash_potion", "water"),
      recipe("splash_potion", "water", "nether_wart", "splash_potion", "awkward"),
      recipe("splash_potion", "awkward", "golden_carrot", "splash_potion", "night_vision"),
    ).flatMap(Brewing::parse)
    val chain = Brewing.chain(wateryFirst.reversed(), Bottle("splash_potion", "night_vision"))!!
    assertEquals(listOf("nether_wart", "golden_carrot", "gunpowder"), chain.map { it.reagent })
  }

  @Test fun `a potion nobody brews has no chain`() {
    assertNull(Brewing.chain(brews, Bottle("potion", "luck")))
  }

  @Test fun `names match ids first, then the shortest id that holds them`() {
    assertEquals("night_vision", Brewing.find(brews, "Night Vision"))
    assertEquals("long_night_vision", Brewing.find(brews, "minecraft:long_night_vision"))
    assertEquals("invisibility", Brewing.find(brews, "invis"))
    assertNull(Brewing.find(brews, "luck"))
  }

  @Test fun `names carry their form and the words players use`() {
    assertEquals("night_vision" to "splash_potion", Brewing.split("Splash Potion of Night Vision"))
    assertEquals("night_vision" to null, Brewing.split("night_vision_potions"))
    assertEquals("night_vision", Brewing.find(brews, "lingering night vision"))
    assertEquals("long_night_vision", Brewing.find(brews, "extended night vision"))
    val speedy = brews + Brewing.parse(recipe("potion", "awkward", "sugar", "potion", "swiftness")) + Brewing.parse(recipe("potion", "swiftness", "glowstone_dust", "potion", "strong_swiftness"))
    assertEquals("swiftness", Brewing.find(speedy, "speed"))
    assertEquals("strong_swiftness", Brewing.find(speedy, "speed II"))
    assertEquals("splash_potion", Brewing.form("splash"))
    assertEquals("lingering_potion", Brewing.form("Lingering Potion"))
    assertEquals("potion", Brewing.form("drinkable"))
    assertNull(Brewing.form("cloud"))
  }

  @Test fun `stands fill three to one, own bottles first`() {
    assertEquals(listOf(Brewing.Fill(0, 3)), Brewing.fill(3, 4, emptyMap()))
    assertEquals(listOf(Brewing.Fill(2, 3), Brewing.Fill(2, 1)), Brewing.fill(4, 4, mapOf(2 to 4)))
    assertEquals(listOf(Brewing.Fill(2, 2), Brewing.Fill(1, 3), Brewing.Fill(0, 2)), Brewing.fill(7, 4, mapOf(1 to 3, 2 to 2)))
    assertEquals(listOf(Brewing.Fill(0, 3), Brewing.Fill(0, 3)), Brewing.fill(9, 2, emptyMap()))
  }

  @Test fun `stands kept ready brew only what the potion needs`() {
    val none = { _: Int, _: Int -> 0 }
    // Four stands of water bottles, three potions wanted: one stand, the others stay ready.
    assertEquals(listOf(0 to 0), Brewing.standing(List(4) { Brewing.Held(0, 3) }, 3, none))
    // Six potions: two stands.
    assertEquals(listOf(0 to 0, 1 to 0), Brewing.standing(List(4) { Brewing.Held(0, 3) }, 6, none))
  }

  @Test fun `stands further along go first and fill up to three`() {
    val asked = mutableListOf<Pair<Int, Int>>()
    val plenty = { step: Int, wanted: Int -> asked += step to wanted; wanted }
    // A stand of water and one of two night vision bottles (step 2): night vision first, filled up by one.
    assertEquals(listOf(1 to 1), Brewing.standing(listOf(Brewing.Held(0, 3), Brewing.Held(2, 2)), 3, plenty))
    assertEquals(listOf(2 to 1), asked)
    // One water bottle in a stand, nothing to fill it with: it brews alone, and the next stand makes up the rest.
    assertEquals(listOf(0 to 0, 1 to 0), Brewing.standing(listOf(Brewing.Held(0, 1), Brewing.Held(0, 3)), 3) { _, _ -> 0 })
    // Never more than the potion needs, nor a stand's three.
    assertEquals(listOf(0 to 1), Brewing.standing(listOf(Brewing.Held(0, 1)), 2) { _, wanted -> wanted + 5 })
  }

  @Test fun `more loads than stands brew in rounds, evenly`() {
    assertEquals(listOf(listOf(1, 3, 5), listOf(2, 4)), Brewing.rounds(listOf(1, 2, 3, 4, 5), 2))
    assertEquals(listOf(listOf(1), listOf(2)), Brewing.rounds(listOf(1, 2), 4))
    assertEquals(emptyList(), Brewing.rounds(listOf(1), 0))
  }

  @Test fun `the 1-21 potions go by the names the game shows`() {
    val made = listOf(
      recipe("potion", "water", "nether_wart", "potion", "awkward"),
      recipe("potion", "awkward", "stone", "potion", "infested"),
      recipe("potion", "awkward", "breeze_rod", "potion", "wind_charged"),
    ).flatMap(Brewing::parse)
    assertEquals("infested", Brewing.find(made, "infestation"))
    assertEquals("infested", Brewing.find(made, "Potion of Infestation"))
    assertEquals("infested", Brewing.find(made, "minecraft:infested"))
    assertEquals("wind_charged", Brewing.find(made, "potion of wind charging"))
    assertEquals(listOf("nether_wart", "stone"), Brewing.chain(made, Bottle("potion", "infested"))!!.map { it.reagent })
    // A name the brews don't hold goes to the catalog, which knows every language.
    assertEquals("infested", Brewing.find(made, "зелье заражения") { if (it == "зелье заражения") "infested" else null })
    assertNull(Brewing.find(made, "зелье полёта") { "levitation" })
  }

  @Test fun `a plugin's bottle is its id alone`() {
    val bile = Brewing.Brew(Bottle("potion", "water"), "redbull:bull_bile", Bottle("redbull:crude_taurine", "redbull:crude_taurine"))
    assertEquals("redbull:crude_taurine", bile.to.label)
    assertEquals("potion water", bile.from.label)
    assertEquals(Bottle("potion", "water"), Brewing.bottleOf("potion water"))
    assertEquals(Bottle("splash_potion", "healing"), Brewing.bottleOf("splash_potion minecraft:healing"))
    assertEquals(Bottle("redbull:bile", "redbull:bile"), Brewing.bottleOf("redbull:bile"))
    assertEquals(listOf(bile), Brewing.chain(listOf(bile), bile.to))
    assertEquals("redbull:crude_taurine", Brewing.find(listOf(bile), "redbull:crude_taurine"))
  }

  @Test fun `reservations name a bottle, and a snapshot's bottle reads back`() {
    assertEquals("water_bottle", Brewing.key(Brewing.WATER))
    assertEquals("splash_potion:healing", Brewing.key(Bottle("splash_potion", "healing")))
    assertEquals(Bottle("potion", "awkward"), Brewing.stored("potion:awkward"))
  }

  @Test fun `a stand's load keeps its fields in a snapshot`() {
    val work = Brewing.Work(1, 2, 3, standing = true, extra = 1)
    assertEquals("""{"potion":1,"step":2,"bottles":3,"standing":true,"extra":1}""", work.json().toString())
    val back = Brewing.Work.of(work.json())
    assertEquals(listOf(1, 2, 3, 1), listOf(back.potion, back.step, back.bottles, back.extra))
    assertEquals(true, back.standing)
    val empty = Brewing.Work.of(kotlinx.serialization.json.JsonObject(emptyMap()))
    assertEquals(listOf(0, 0, 0, 0), listOf(empty.potion, empty.step, empty.bottles, empty.extra))
    assertEquals(false, empty.standing)
  }

  @Test fun `bottles in a stand fit a step of the chain, or say why not`() {
    val chain = Brewing.chain(brews, Bottle("potion", "night_vision"))!!
    assertEquals(0, Brewing.fit(null, chain))
    assertEquals(1, Brewing.fit(Bottle("potion", "awkward"), chain))
    assertNull(Brewing.fit(Bottle("potion", "mundane"), chain))
    assertEquals("it holds 3 finished potion night_vision; collect them first", Brewing.mismatch(Bottle("potion", "night_vision"), 3, listOf(chain)))
    assertEquals("its 2 × potion mundane aren't a step toward this potion; the player takes them out first", Brewing.mismatch(Bottle("potion", "mundane"), 2, listOf(chain)))
  }
}
