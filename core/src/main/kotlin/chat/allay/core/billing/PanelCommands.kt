package chat.allay.core.billing

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import chat.allay.core.Audience
import chat.allay.core.Config
import chat.allay.core.ErrorHandler
import chat.allay.core.Lang
import chat.allay.core.Legacy
import chat.allay.core.Locales
import chat.allay.core.Permissions
import chat.allay.core.Platform
import chat.allay.core.PlayerAudience
import chat.allay.core.Window
import chat.allay.core.backend.ApiError
import chat.allay.core.backend.ApiErrorException
import chat.allay.core.backend.ErrorCodes
import chat.allay.core.menus.Chest
import chat.allay.core.send

/**
 * `/allay panel` (since 7.0, decision-11, TASK-10.10): the operator's one place. A player gets a chest the platform
 * draws ([PanelLayout]): on allay.chat the plan, the limit, and the trial, changing the plan, top-ups, restoring a
 * purchase, and the server control panel; with the server's own key the key, the model, and what it spent; on a
 * self-hosted backend whether it answers, the plugin's limits, Reload, and the Allay panel. The console gets the same as
 * lines and the panel's link.
 *
 * Tiles sell nothing. A card goes through the server control panel, with the plan or top-up in its address; Stars
 * through an invoice link the backend makes, which opens Telegram's payment form at once. Both come in a window, with
 * Open and Copy, to whoever clicked alone, and never reach the log. Buying needs allay.admin; allay.panel.view looks.
 * The operator's country picks the ways to pay (Russia and Belarus: Stars only), and only its two letters leave.
 */
class PanelCommands(
  private val platform: Platform,
  private val config: Config,
  private val locales: Locales,
  private val billing: Billing,
  private val setup: AdminSetup,
  private val credentials: Credentials,
  private val commands: BillingCommands,
  private val spent: () -> PanelLayout.Spent,
  private val chest: (PlayerAudience, Chest?) -> Unit,
  private val reload: (PlayerAudience) -> Unit,
  private val scope: CoroutineScope,
) {
  /** Called after a payment link went out (the watch then looks for the payment more often). */
  @Volatile var linked: () -> Unit = {}

  /** What the chest shows, as the backend answered. */
  private sealed interface View {
    data class Hosted(val status: LicenseStatus) : View
    data object NoLicense : View
    data object Byok : View
    data class SelfHosted(val health: BackendHealth?) : View
  }

  /** `/allay panel`: the chest for a player, lines and the link for the console. */
  fun open(sender: Audience) {
    val lang = locales.of(sender)
    if (!sender.can(Permissions.ADMIN) && !sender.can(Permissions.PANEL_VIEW)) return lang.send(sender, "messages.no_permission")
    request(sender) {
      val view = load(sender)
      val player = sender as? PlayerAudience
      if (player != null) return@request { show(player, view) }
      val lines = console(sender, view)
      return@request { lines.forEach { sender.send(Legacy.color(it)) } }
    }
  }

  private fun buyer(sender: Audience) = sender.can(Permissions.ADMIN)

  private fun layout(sender: Audience) = PanelLayout(locales.of(sender), commands.zone(sender), buyer(sender))

  /** Off the server thread: the backend's answer, and a license for an admin of a server that has none yet. */
  private fun load(sender: Audience): View {
    if (credentials.token != null) return View.SelfHosted(runCatching { billing.health() }.getOrNull())
    if (credentials.byok) return View.Byok
    val license = billing.license
    if (license.broken) throw ApiErrorException(ApiError(Billing.LICENSE_FILE_BROKEN, "license.key holds no license"))
    if (license.read() == null) {
      // Without a license only a backend with billing off answers 200; anything else means there's none yet.
      val status = runCatching { billing.status() }.getOrNull()
      if (status?.billing == false) return View.SelfHosted(runCatching { billing.health() }.getOrNull())
      if (!buyer(sender)) return View.NoLicense
      val claim = billing.link(platform.motd, platform.maxPlayers)
      if (!claim.billing) return View.SelfHosted(runCatching { billing.health() }.getOrNull())
      if (claim.license != null) platform.log.info("A new license is saved in ${License.FILE}")
    }
    val status = billing.status(country(sender))
    return if (status.billing) View.Hosted(status) else View.SelfHosted(runCatching { billing.health() }.getOrNull())
  }

  /** The operator's country from GeoIP, only for the ways to pay; the console has none. */
  private fun country(sender: Audience): String? = sender.uuid?.let(locales::country)

  private fun show(player: PlayerAudience, view: View) {
    val lang = locales.of(player)
    val layout = layout(player)
    val actions = actions(player, view)
    when (view) {
      is View.Hosted -> chest(player, layout.hosted(view.status, billing.license.id, actions))
      View.Byok -> chest(player, layout.byok(config.provider, spent(), billing.license.id != null, actions))
      is View.SelfHosted -> chest(player, selfHosted(layout, player, view, actions))
      View.NoLicense -> lang.send(player, "panel.no_license")
    }
  }

  private fun selfHosted(layout: PanelLayout, sender: Audience, view: View.SelfHosted, actions: PanelLayout.Actions) =
    layout.selfHosted(config.server.url, credentials.token, view.health, config.models, config.quota, spent(), sender.can(Permissions.RELOAD), actions)

  /** The console reads the info tiles as lines, then the panel's link: the console asked, so it may print it. */
  private fun console(sender: Audience, view: View): List<String> {
    val lang = locales.of(sender)
    val layout = layout(sender)
    val none = object : PanelLayout.Actions {
      override fun main() {}
      override fun close() {}
      override fun plans() {}
      override fun topups() {}
      override fun restore() {}
      override fun panel() {}
      override fun methods(plan: LicenseStatus.Plan) {}
      override fun pay(plan: LicenseStatus.Plan, method: String) {}
      override fun topup(preset: LicenseStatus.Preset) {}
      override fun reload() {}
      override fun recover() {}
      override fun legacyPay() {}
    }
    val chest = when (view) {
      is View.Hosted -> layout.hosted(view.status, billing.license.id, none)
      View.Byok -> layout.byok(config.provider, spent(), billing.license.id != null, none)
      is View.SelfHosted -> selfHosted(layout, sender, view, none)
      View.NoLicense -> return listOf(lang.text("panel.no_license"))
    }
    val link = runCatching {
      if (view is View.Hosted && view.status.plans.isEmpty() && view.status.methods.isEmpty()) null
      else if (view == View.Byok && billing.license.id == null) null
      else billing.panelLink(null, buyer(sender))
    }.getOrElse { error -> return layout.lines(chest) + failure(lang, sender, error) }
    return layout.lines(chest) + listOfNotNull(link?.let {
      val title = lang.text(if (it.panel == "allay") "panel.window.allay_title" else "panel.window.server_title")
      lang.text("panel.console_link", "title" to title, "url" to web(it.url))
    })
  }

  private fun actions(player: PlayerAudience, view: View): PanelLayout.Actions = object : PanelLayout.Actions {
    private val status get() = (view as? View.Hosted)?.status
    private val layout get() = layout(player)

    override fun main() = open(player)

    override fun close() = chest(player, null)

    override fun plans() {
      val status = status ?: return
      if (buyer(player)) chest(player, layout.plans(status, this))
    }

    override fun topups() {
      val status = status ?: return
      if (buyer(player)) chest(player, layout.topups(status, this))
    }

    override fun methods(plan: LicenseStatus.Plan) {
      val status = status ?: return
      if (buyer(player)) chest(player, layout.methods(status, plan, this))
    }

    override fun pay(plan: LicenseStatus.Plan, method: String) {
      if (!buyer(player)) return
      val name = layout.planName(plan)
      if (method == PanelLayout.CARD) {
        val price = layout.eur(plan.eur ?: return)
        link(player, "card_title", listOf("card_plan" to arrayOf("plan" to name, "price" to price)), "once") { serverLink(player, "plan" to plan.id) }
      } else {
        val key = if (plan.stars_renews) "stars_plan_renews" else "stars_plan"
        link(player, "stars_title", listOf(key to arrayOf("plan" to name, "stars" to (plan.stars ?: 0))), "stars_payer") {
          web(billing.stars(plan = plan.id, locale = locale(player)).url)
        }
      }
    }

    override fun topup(preset: LicenseStatus.Preset) {
      if (!buyer(player)) return
      val percent = PanelLayout.whole(preset.percent)
      if (preset.method == PanelLayout.CARD) {
        val eur = preset.eur ?: return
        link(player, "card_title", listOf("card_topup" to arrayOf("percent" to percent, "price" to layout.eur(eur))), "once") {
          serverLink(player, "topup" to eur.toBigDecimal().stripTrailingZeros().toPlainString())
        }
      } else {
        val stars = preset.stars ?: return
        link(player, "stars_title", listOf("stars_topup" to arrayOf("percent" to percent, "stars" to stars)), "stars_payer") {
          web(billing.stars(topup = stars, locale = locale(player)).url)
        }
      }
    }

    override fun restore() {
      if (buyer(player)) link(player, "restore_title", listOf("restore" to emptyArray()), "once") { serverLink(player, "open" to "restore") }
    }

    override fun panel() = when (view) {
      is View.SelfHosted -> allayPanel(player, recover = false)
      else -> link(player, "server_title", listOf("server" to emptyArray()), "once", pays = false) { serverLink(player) }
    }

    override fun recover() {
      if (buyer(player)) allayPanel(player, recover = true)
    }

    override fun reload() {
      if (!player.can(Permissions.RELOAD)) return
      chest(player, null)
      this@PanelCommands.reload(player)
    }

    override fun legacyPay() {
      if (!buyer(player)) return
      chest(player, null)
      commands.link(player)
    }
  }

  /** The Allay panel of a self-hosted backend: sign-in, setup while nobody can sign in, or the recovery link. */
  private fun allayPanel(player: PlayerAudience, recover: Boolean) {
    val lang = locales.of(player)
    chest(player, null)
    request(player) {
      val answer = try {
        billing.panelLink(player.uuid.toString(), buyer(player), recover)
      } catch (error: ApiErrorException) {
        // A backend before 7.0 has no /api/v2/panel/link: /allay init's links, as before.
        if (error.apiError.statusCode != 404) throw error
        null
      }
      val (url, mode) = answer?.let { web(it.url) to (it.mode ?: "signin") } ?: when (val init = setup.init()) {
        is AdminInit.Link -> init.url to "setup"
        is AdminInit.Recovery -> init.url to "recover"
        is AdminInit.Exists -> (init.url ?: throw ApiErrorException(ApiError(ErrorCodes.PARSE_ERROR, "no url"))) to "signin"
        AdminInit.NotSelfHosted, AdminInit.Unsupported -> return@request { lang.send(player, "admin.init.unsupported") }
      }
      platform.log.info("${player.name} asked for an Allay panel link")
      val paragraphs = when (mode) {
        "setup" -> listOf("allay_setup", "allay_setup_once")
        "recover" -> listOf("allay_recover", "allay_recover_once")
        else -> listOf("allay_signin")
      };
      { window(player, "allay_title", paragraphs.map { it to emptyArray<Pair<String, Any?>>() }, url) }
    }
  }

  /** A one-time link into the server control panel; [query] is the pick it opens at, in the address, never a secret. */
  private fun serverLink(player: PlayerAudience, vararg query: Pair<String, String>): String =
    withQuery(web(billing.panelLink(player.uuid.toString(), buyer(player)).url), *query)

  /**
   * Fetches a link off the server thread and shows it in a window to [player] alone: [title] and [paragraphs] are
   * `panel.window` keys, [note] the grey line under them. Only the fact goes to the log, never the link.
   */
  private fun link(player: PlayerAudience, title: String, paragraphs: List<Pair<String, Array<out Pair<String, Any?>>>>, note: String, pays: Boolean = true, fetch: () -> String) {
    chest(player, null)
    request(player) {
      val url = fetch()
      platform.log.info("${player.name} asked for ${if (pays) "a payment" else "a server control panel"} link")
      if (pays) linked();
      { window(player, title, paragraphs + (note to emptyArray()), url) }
    }
  }

  private fun window(player: PlayerAudience, title: String, paragraphs: List<Pair<String, Array<out Pair<String, Any?>>>>, url: String) {
    val lang = locales.of(player)
    player.show(Window(
      lang.text("panel.window.$title"),
      paragraphs.map { (key, values) -> lang.text("panel.window.$key", *values) },
      listOf(
        Window.Button(Legacy.color(lang.text("panel.window.open")), Legacy.color(lang.text("panel.window.open_hover")), 150, url = url),
        Window.Button(Legacy.color(lang.text("panel.window.copy")), Legacy.color(lang.text("panel.window.copy_hover")), 150, copy = url),
      ),
      2, Window.BODY, exit = Window.button(lang, "panel.window.back", "panel.window.back_hover", "/allay panel"),
    ))
  }

  /** The invoice's language: the backend writes en, ru, es, pt, and de. */
  private fun locale(player: PlayerAudience) = locales.of(player).code.substringBefore('_')

  private fun failure(lang: Lang, sender: Audience, error: Throwable): String = when {
    error is ApiErrorException && error.apiError.statusCode == 404 -> lang.text("billing.unsupported")
    error is ApiErrorException && error.apiError.code == ErrorCodes.LICENSE_INVALID -> lang.text("billing.license_invalid")
    error is ApiErrorException && error.apiError.code == Billing.LICENSE_FILE_BROKEN -> lang.text("billing.license_broken")
    error is ApiErrorException -> credentials.scrub(ErrorHandler.message(lang, error.apiError, commands.zone(sender)))
    else -> {
      platform.log.warning("Panel request failed: ${credentials.scrub(error.toString())}")
      ErrorHandler.message(lang, error)
    }
  }

  /** Runs [block] off the server thread, then what it returns on it; a failure reaches [sender] as their error text. */
  private fun request(sender: Audience, block: () -> (() -> Unit)) {
    val lang = locales.of(sender)
    scope.launch(Dispatchers.IO) {
      val then = try {
        block()
      } catch (error: Exception) {
        val text = failure(lang, sender, error);
        { sender.send(Legacy.color(text)) }
      }
      platform.scheduler.main(then)
    }
  }

  companion object {
    /**
     * [url] with [query] before its `#`: the token stays in the fragment, which never reaches a server's log, and the
     * site's enter page reads the pick (`plan`, `topup`, `open`) from the query.
     */
    fun withQuery(url: String, vararg query: Pair<String, String>): String {
      if (query.isEmpty()) return url
      val fragment = url.indexOf('#').takeIf { it >= 0 }
      val base = if (fragment == null) url else url.substring(0, fragment)
      val tail = if (fragment == null) "" else url.substring(fragment)
      val params = query.joinToString("&") { (key, value) -> "${encode(key)}=${encode(value)}" }
      return base + (if ('?' in base) "&" else "?") + params + tail
    }

    private fun encode(text: String) = java.net.URLEncoder.encode(text, Charsets.UTF_8)

    /** A link from the backend only as a web address: a window's button would open anything else too. */
    fun web(url: String): String =
      url.takeIf { it.startsWith("https://") || it.startsWith("http://") } ?: throw ApiErrorException(ApiError(ErrorCodes.PARSE_ERROR, "not a web address"))
  }
}
