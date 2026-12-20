package chat.allay.core.billing

import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt
import chat.allay.core.Config
import chat.allay.core.Lang
import chat.allay.core.menus.Chest

/**
 * The screens of `/allay panel`'s chest as data (TASK-10.10): what each slot shows and what a click does, the same on
 * every platform. [buyer] holds allay.admin and sees the tiles that buy; allay.panel.view sees the rest. No tile sells
 * by itself: each hands over to [Actions], which brings a link.
 */
class PanelLayout(private val lang: Lang, private val zone: ZoneId, private val buyer: Boolean) {
  /** What the tiles do; [PanelCommands] runs them. */
  interface Actions {
    fun main()
    fun close()
    fun plans()
    fun topups()
    fun restore()
    fun panel()
    /** The ways to pay for [plan], when there's more than one. */
    fun methods(plan: LicenseStatus.Plan)
    fun pay(plan: LicenseStatus.Plan, method: String)
    fun topup(preset: LicenseStatus.Preset)
    fun reload()
    fun recover()
    /** A backend before 7.0 lists no plans: the pay page by `/allay link`'s code, as before. */
    fun legacyPay()
  }

  /** What a server with its own key or its own backend spent, as the plugin counted it. */
  data class Spent(val month: Double, val total: Double, val questions: Long)

  /** allay.chat with a subscription, a trial, or nothing yet: the plan, the limit, and the ways on. */
  fun hosted(status: LicenseStatus, licenseId: String?, actions: Actions): Chest {
    val tiles = mutableListOf(header(status, licenseId), limit(status), close(actions))
    val legacy = status.plans.isEmpty() && status.methods.isEmpty()
    if (buyer) {
      val paid = status.active && status.plan != null && status.trial == null
      tiles += Chest.Tile(PLANS, "emerald", text(if (paid) "plans_switch" else "plans"),
        listOf(text(if (paid) "plans_switch_what" else "plans_what"), "", text("click")), click = if (legacy) actions::legacyPay else actions::plans)
      if (status.topups?.available == true) {
        tiles += Chest.Tile(TOPUP, "gold_ingot", text("topup"), listOf(text("topup_what"), "", text("click")), click = actions::topups)
      }
      if (!legacy) tiles += Chest.Tile(RESTORE, "recovery_compass", text("restore"), listOf(text("restore_what"), "", text("click")), click = actions::restore)
    }
    if (!legacy) tiles += Chest.Tile(OPEN, "compass", text("open"), listOfNotNull(text("open_what"), text("view_only").takeIf { !buyer }, "", text("click")), click = actions::panel)
    return Chest(text("title"), ROWS, tiles)
  }

  /** allay.chat with the server's own key: the key, the model, and what it spent. Nothing to buy. */
  fun byok(provider: Config.Provider, spent: Spent, licensed: Boolean, actions: Actions): Chest {
    val key = if (provider.apiKey.isEmpty()) lang.text("billing.status.no_key") else lang.text("billing.status.key", "key" to Secrets.mask(provider.apiKey))
    val tiles = mutableListOf(
      Chest.Tile(HEADER, "allay_spawn_egg", text("byok_header"), listOf(
        lang.text("billing.status.base_url", "url" to provider.baseUrl),
        lang.text("billing.status.model", "model" to provider.model.ifEmpty { lang.text("billing.status.default_model") }),
        lang.text("billing.status.search_model", "model" to provider.searchModel.ifEmpty { lang.text("billing.status.no_search") }),
        key,
      )),
      spent(spent),
      close(actions),
    )
    if (licensed) tiles += Chest.Tile(OPEN, "compass", text("open"), listOfNotNull(text("open_what"), "", text("click")), click = actions::panel)
    return Chest(text("title"), ROWS, tiles)
  }

  /**
   * A self-hosted backend: whether it answers and its version, the models and the plugin's limits by tier, what this
   * month cost, Reload for allay.reload, and the Allay panel with a way back in for a forgotten password.
   */
  fun selfHosted(url: String, token: String?, health: BackendHealth?, models: ModelTiers, quota: QuotaSettings, spent: Spent, reload: Boolean, actions: Actions): Chest {
    val backend = listOfNotNull(
      text("self_url", "url" to url),
      if (health == null) text("self_down") else text("self_up", "version" to (health.version ?: "?")),
      token?.let { lang.text("billing.status.token", "token" to Secrets.mask(it)) },
    )
    val modelLines = listOf(text("model_default")) + models.models.map { (tier, model) -> text("model_tier", "tier" to tier, "model" to model) }
    val limits = when {
      quota.error != null -> listOf(text("limits_error", "reason" to quota.error))
      !quota.enabled -> listOf(text("limits_off"))
      else -> listOfNotNull(
        text("limits_month", "usd" to usd(quota.monthlyUsd), "spent" to usd(spent.month)),
        text("limits_daily").takeIf { quota.daily },
      ) + quota.tiers.map { (tier, weight) -> text("limits_tier", "tier" to tier, "weight" to number(weight)) }
    }
    val tiles = mutableListOf(
      Chest.Tile(HEADER, "allay_spawn_egg", text("self_header"), backend),
      Chest.Tile(LIMIT, "knowledge_book", text("models"), modelLines),
      Chest.Tile(PLANS, "clock", text("limits"), limits + "" + text("spent_month", "usd" to usd(spent.month))),
      Chest.Tile(OPEN, "compass", text("allay_open"), listOf(text("allay_open_what"), "", text("click")), click = actions::panel),
      close(actions),
    )
    if (reload) tiles += Chest.Tile(TOPUP, "repeating_command_block", text("reload"), listOf(text("reload_what"), "", text("click")), click = actions::reload)
    if (buyer) tiles += Chest.Tile(RESTORE, "tripwire_hook", text("allay_recover"), listOf(text("allay_recover_what"), "", text("click")), click = actions::recover)
    return Chest(text("title"), ROWS, tiles)
  }

  /** The plans on sale, each with its prices and, while a plan runs, what switching to it gives. */
  fun plans(status: LicenseStatus, actions: Actions): Chest {
    val plans = status.plans.take(PLAN_ROW * 2)
    val slots = plans.chunked(PLAN_ROW).flatMapIndexed { row, chunk -> centered(chunk.size).map { 9 * (row + 1) + it } }
    val tiles = plans.mapIndexed { index, plan ->
      val ways = ways(status, plan)
      val current = status.active && plan.id == status.plan
      val lore = buildList {
        plan.eur?.let { add(text(if (plan.card_renews) "price_card_renews" else "price_card", "price" to eur(it))) }
        plan.stars?.let { add(text(if (plan.stars_renews) "price_stars_renews" else "price_stars", "stars" to it)) }
        plan.switch?.let { switch ->
          add(text("switch_bonus", "percent" to whole(switch.bonus_percent)))
          switch.limit_percent?.let { add(text("switch_limit", "percent" to whole(it))) }
        }
        if (current) add(text("current"))
        add("")
        add(text(if (ways.isEmpty()) "not_sold" else "pay_click"))
      }
      val click: (() -> Unit)? = when (ways.size) {
        0 -> null
        1 -> { { actions.pay(plan, ways.single()) } }
        else -> { { actions.methods(plan) } }
      }
      val year = (plan.days ?: if (plan.id.endsWith("year")) 365 else 0) >= 365
      Chest.Tile(slots[index], if (plan.tier == "advanced") "diamond" else "emerald", (if (current) "&6" else "&a") + planName(plan), lore, glint = year, click = click)
    }
    val rows = if (plans.size > PLAN_ROW) 4 else 3
    return Chest(text("plans_title"), rows, tiles + back(rows, actions))
  }

  /** Card or Stars for [plan], the default first. */
  fun methods(status: LicenseStatus, plan: LicenseStatus.Plan, actions: Actions): Chest {
    val tiles = ways(status, plan).take(2).mapIndexed { index, method ->
      val slot = if (index == 0) 11 else 15
      if (method == CARD) {
        Chest.Tile(slot, "paper", text("card", "price" to eur(plan.eur ?: 0.0)), listOf(text("card_what"), "", text("click")), click = { actions.pay(plan, CARD) })
      } else {
        Chest.Tile(slot, "nether_star", text("stars", "stars" to (plan.stars ?: 0)), listOf(text("stars_what"), "", text("click")), click = { actions.pay(plan, STARS) })
      }
    }
    return Chest(text("methods_title", "plan" to planName(plan)), 3, tiles + back(3, actions))
  }

  /** The top-ups on sale, by card in one row and in Stars in the next, the default way first. */
  fun topups(status: LicenseStatus, actions: Actions): Chest {
    val presets = status.topups?.presets.orEmpty()
    val order = status.methods.ifEmpty { listOf(CARD, STARS) }
    val tier = status.topups?.tier?.let(::tierName)
    val tiles = order.filter { method -> presets.any { it.method == method } }.take(2).flatMapIndexed { row, method ->
      presets.filter { it.method == method }.take(7).mapIndexed { index, preset ->
        val price = if (method == CARD) text("topup_card", "price" to eur(preset.eur ?: 0.0)) else text("topup_stars", "stars" to (preset.stars ?: 0))
        Chest.Tile(10 + row * 9 + index, TOPUP_ITEMS[index.coerceAtMost(TOPUP_ITEMS.lastIndex)], text("topup_tile", "percent" to whole(preset.percent)),
          listOfNotNull(price, tier?.let { text("topup_tier", "tier" to it) }, text("topup_rules"), "", text("pay_click")), click = { actions.topup(preset) })
      }
    }
    return Chest(text("topups_title"), 4, tiles + back(4, actions))
  }

  /** The ways that sell [plan] now, in the order the backend gave, the default first. */
  fun ways(status: LicenseStatus, plan: LicenseStatus.Plan): List<String> =
    status.methods.ifEmpty { listOf(CARD, STARS) }.filter { (it == CARD && plan.eur != null) || (it == STARS && plan.stars != null) }

  /** A plan as people read it: a name the backend gave, else its tier and period, like “Advanced · month”. */
  fun planName(plan: LicenseStatus.Plan): String =
    plan.name?.let { names -> names[lang.code] ?: names["en"] ?: names.values.firstOrNull() } ?: planName(plan.id, plan.tier, plan.days)

  fun planName(id: String, tier: String? = null, days: Int? = null): String {
    val period = days?.takeIf { it > 0 } ?: when {
      id.endsWith("week") -> 7
      id.endsWith("month") -> 30
      id.endsWith("year") -> 365
      else -> 0
    }
    val periodName = when (period) {
      7 -> text("periods.week")
      30 -> text("periods.month")
      365 -> text("periods.year")
      0 -> null
      else -> text("periods.days", "n" to period)
    }
    val tierName = tierName(tier ?: if ("advanced" in id) "advanced" else "basic")
    val name = periodName?.let { text("plan_name", "tier" to tierName, "period" to it) } ?: id
    return if (id.startsWith("solo")) text("solo", "plan" to name) else name
  }

  fun tierName(tier: String): String = "panel.tiers.$tier".takeIf(lang::has)?.let(lang::text) ?: tier.replaceFirstChar { it.uppercase() }

  /** A price in euros as the reader writes it: “€7.50”, «7,50 €». */
  fun eur(amount: Double): String {
    val locale = Locale.forLanguageTag(lang.code.replace('_', '-'))
    val number = if (amount % 1.0 == 0.0) amount.toLong().toString() else String.format(locale, "%.2f", amount)
    return text("eur", "amount" to number)
  }

  /** The info tiles' lines, for the console: everything that doesn't do something. */
  fun lines(chest: Chest): List<String> = chest.tiles.filter { it.click == null }.flatMap { listOf(it.name) + it.lore.filter(String::isNotEmpty) }

  private fun header(status: LicenseStatus, licenseId: String?): Chest.Tile {
    val until = BillingDates.format(lang, status.paid_until, zone)
    val trial = status.plan == null && status.trial != null
    val name = when {
      trial -> text("header_trial")
      status.plan != null -> text("header_plan", "plan" to planName(status.plan, status.plans.firstOrNull { it.id == status.plan }?.tier, null))
      else -> text("header_none")
    }
    val lore = buildList {
      when {
        trial && status.trial == "active" -> add(BillingDates.format(lang, status.trial_ends_at, zone)?.let { text("trial_until", "date" to it) } ?: text("trial_active"))
        trial -> add(text("trial_over"))
        status.plan == null || until == null -> add(text("unpaid"))
        status.active -> add(text("plan_until", "date" to until))
        else -> add(text("plan_ended", "date" to until))
      }
      status.tier?.let { add(text("tier", "tier" to tierName(it))) }
      if (status.plan != null && status.active && !trial) add(text(when {
        !status.renews -> "no_renew"
        status.method == STARS -> "renews_stars"
        status.method == CARD -> "renews_card"
        else -> "renews"
      }))
      (status.license_id ?: licenseId)?.let { add(text("license", "id" to it)) }
    }
    return Chest.Tile(HEADER, "allay_spawn_egg", name, lore)
  }

  private fun limit(status: LicenseStatus): Chest.Tile {
    val quota = status.quota?.takeIf { status.active } ?: return Chest.Tile(LIMIT, "glass_bottle", text("limit_none"), listOf(text("limit_inactive")))
    val used = QuotaBar.percent(quota.used_percent)
    val lore = buildList {
      add(QuotaBar.render(quota.used_percent))
      BillingDates.format(lang, quota.resets_at, zone)?.let { add(text("limit_refills", "date" to it)) }
      status.bonus_percent?.takeIf { it > 0 }?.let { add(text("bonus", "percent" to whole(it))) }
      status.topup_percent?.takeIf { it > 0 }?.let { add(text("topped", "percent" to whole(it))) }
    }
    return Chest.Tile(LIMIT, "experience_bottle", text("limit", "percent" to used), lore)
  }

  private fun spent(spent: Spent) = Chest.Tile(LIMIT, "gold_nugget", text("spent"), listOf(
    text("spent_month", "usd" to usd(spent.month)),
    text("spent_total", "usd" to usd(spent.total), "count" to spent.questions),
    text("spent_note"),
  ))

  private fun close(actions: Actions) = Chest.Tile(CLOSE, "barrier", text("close"), click = actions::close)

  private fun back(rows: Int, actions: Actions) = Chest.Tile(rows * 9 - 5, "arrow", text("back"), click = actions::main)

  private fun text(key: String, vararg values: Pair<String, Any?>) = lang.text("panel.$key", *values)

  companion object {
    const val CARD = "card"
    const val STARS = "stars"

    /** Five rows: who and how much on top, what to do in the middle, open and close at the bottom. */
    const val ROWS = 5
    const val HEADER = 4
    const val LIMIT = 20
    const val PLANS = 22
    const val TOPUP = 24
    const val RESTORE = 38
    const val CLOSE = 40
    const val OPEN = 42

    /** Plans in a row, at most; each row sits in the middle of the chest. */
    private const val PLAN_ROW = 7

    /**
     * The columns of [count] tiles in the middle of a row of nine: an odd count around the middle column, an even
     * one with the middle column left empty, so both halves mirror each other.
     */
    fun centered(count: Int): List<Int> {
      val half = (1..count / 2).toList()
      return half.reversed().map { 4 - it } + listOfNotNull(4.takeIf { count % 2 == 1 }) + half.map { 4 + it }
    }
    private val TOPUP_ITEMS = listOf("gold_nugget", "gold_ingot", "raw_gold", "gold_block", "gold_block", "gold_block", "gold_block")

    /** Whole percents, as people read “+14 %”. */
    fun whole(percent: Double): Int = percent.roundToInt()

    /** US dollars with cents; only a key of the server's own or its own backend shows them. */
    fun usd(amount: Double): String = "$" + String.format(Locale.ROOT, "%.2f", amount)

    private fun number(value: Double): String = if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()
  }
}
