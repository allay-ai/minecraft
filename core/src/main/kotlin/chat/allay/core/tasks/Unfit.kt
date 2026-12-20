package chat.allay.core.tasks

/** Why a block can't take part in an agent's work, with a line for the model; players read `automation.unfit.<name>`. */
enum class Unfit(val model: String) {
  TYPE("not the kind of block asked for"),
  CLAIM("the player can't open it (someone's claim, or an unopened structure chest)"),
  HOPPER("a hopper feeds it or pulls from it (a farm or a sorter)"),
  OPEN("someone has it open"),
  FAR("too far from the player"),
  SIGHT("a wall stands between it and the player's eyes"),
  BUSY("it's working on something else");

  val key get() = "automation.unfit.${name.lowercase()}"
}
