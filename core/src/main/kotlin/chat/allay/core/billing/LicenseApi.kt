package chat.allay.core.billing

import kotlinx.serialization.Serializable

/** `GET /api/v2/license`: the license's state. `billing: false` comes from a backend that serves everyone on its own key. */
@Serializable data class LicenseStatus(
  val billing: Boolean = true,
  val license_id: String? = null,
  val linked: Boolean = false,
  val active: Boolean = false,
  /** `week`, `month`, or `year`; null before the first payment. */
  val plan: String? = null,
  val paid_until: String? = null,
  /** A Telegram Stars subscription renews it by itself. */
  val renews: Boolean = false,
  val quota: Quota? = null,
  val last_payment_at: String? = null,
  /** Since backend 7.0: `active` while a trial alone pays, `ended` once it's over with nothing paid, else null. */
  val trial: String? = null,
  // Since backend 7.0, what the server may buy (TASK-10.4): the panel's chest reads them, older plugins ignore them.
  /** `server`, or `solo` for one player. */
  val kind: String? = null,
  /** The tier questions run on now, like `basic` or `advanced`; null while nothing is active. */
  val tier: String? = null,
  val trial_ends_at: String? = null,
  /** How the renewing subscription is paid: `stars`, `card`, or null. */
  val method: String? = null,
  /** A switch's bonus open now, and the top-ups' money left, each against the current plan's limit. */
  val bonus_percent: Double? = null,
  val topup_percent: Double? = null,
  val plans: List<Plan> = emptyList(),
  val topups: Topups? = null,
  /** The ways to pay now, the default first: only `stars` for Russia and Belarus. */
  val methods: List<String> = emptyList(),
) {
  /** How much of this period's budget is spent; [resets_at] is when it refills. */
  @Serializable data class Quota(val used_percent: Double = 0.0, val resets_at: String? = null)

  /**
   * A plan on sale: [stars] and [eur] where that way sells it now, else null. [name] by language for a plan of the
   * backend's own; [switch] while a paid plan runs, with the bonus and the new limit against today's.
   */
  @Serializable data class Plan(
    val id: String,
    val tier: String = "basic",
    val days: Int = 0,
    val stars: Int? = null,
    val eur: Double? = null,
    val stars_renews: Boolean = false,
    val card_renews: Boolean = false,
    val name: Map<String, String>? = null,
    val switch: Switch? = null,
  )

  @Serializable data class Switch(val bonus_percent: Double = 0.0, val limit_percent: Double? = null)

  /** One-off top-ups for the running plan's tier, each as “+N % to the limit”. */
  @Serializable data class Topups(val available: Boolean = false, val tier: String? = null, val presets: List<Preset> = emptyList())

  @Serializable data class Preset(val method: String, val eur: Double? = null, val stars: Int? = null, val percent: Double = 0.0)
}

/** `POST /api/v2/panel/link` (backend 7.0): a one-time link into the server control panel, or the Allay panel's. */
@Serializable data class PanelLink(
  /** `server` on allay.chat, `allay` on a self-hosted backend. */
  val panel: String = "server",
  val url: String,
  val expires_at: String? = null,
  val role: String? = null,
  /** The Allay panel's: `signin`, `setup`, or `recover`. */
  val mode: String? = null,
)

/** `POST /api/v2/license/stars` (backend 7.0): a Telegram invoice link that opens the payment form at once. */
@Serializable data class StarsInvoice(val url: String, val stars: Int = 0, val renews: Boolean = false)

/** `GET /api/health`: the backend's version and whether it bills. */
@Serializable data class BackendHealth(val version: String? = null, val billing: Boolean? = null)

/** `POST /api/v2/license`: a claim code to pay with, and [license] when the backend just made one. */
@Serializable data class LicenseClaim(
  val billing: Boolean = true,
  val license: String? = null,
  val license_id: String? = null,
  val claim_code: String? = null,
  val pay_url: String? = null,
  val claim_expires_at: String? = null,
)
