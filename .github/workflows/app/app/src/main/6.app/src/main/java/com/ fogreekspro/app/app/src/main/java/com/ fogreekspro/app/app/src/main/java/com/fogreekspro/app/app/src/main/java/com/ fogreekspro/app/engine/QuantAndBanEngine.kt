package com.fogreekspro.app.engine

import kotlin.math.abs
import kotlin.math.erf
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

enum class OptionSide { CE, PE }
enum class ModelType { BS, BSM, B76 }

data class OptionSpec(
    val side: OptionSide,
    val spot: Double,
    val futures: Double?,
    val strike: Double,
    val yearsToExpiry: Double,
    val vol: Double,
    val riskFreeRate: Double,
    val dividendYield: Double
)

data class GreeksOut(
    val price: Double,
    val delta: Double,
    val gamma: Double,
    val thetaPerDay: Double,
    val vega1Pct: Double,
    val rho1Pct: Double
)

data class ScenarioOut(
    val originalPrice: Double,
    val newPrice: Double,
    val diffPrice: Double,
    val deltaImpact: Double,
    val gammaImpact: Double,
    val thetaImpact: Double,
    val vegaImpact: Double,
    val estPnl: Double
)

object QuantAndBanEngine {
    private val SQRT_2 = sqrt(2.0)
    private val SQRT_2PI = sqrt(2.0 * Math.PI)

    fun normCdf(x: Double): Double = 0.5 * (1.0 + erf(x / SQRT_2))
    fun normPdf(x: Double): Double = exp(-0.5 * x * x) / SQRT_2PI

    fun priceAndGreeks(spec: OptionSpec, model: ModelType): GreeksOut {
        val t = max(spec.yearsToExpiry, 0.0)
        val r = spec.riskFreeRate
        val q = if (model == ModelType.BS) 0.0 else spec.dividendYield
        val k = spec.strike
        val s = spec.spot

        if (t <= 1e-12) {
            val ref = if (model == ModelType.B76 && (spec.futures ?: 0.0) > 0.0) spec.futures!! else s
            val intrinsic = if (spec.side == OptionSide.CE) max(0.0, ref - k) else max(0.0, k - ref)
            val delta = if (spec.side == OptionSide.CE) {
                if (ref > k) 1.0 else 0.0
            } else {
                if (ref < k) -1.0 else 0.0
            }
            return GreeksOut(intrinsic, delta, 0.0, 0.0, 0.0, 0.0)
        }

        val vol = max(spec.vol, 1e-6)
        val sqrtT = sqrt(t)
        val volSqrtT = vol * sqrtT
        val df = exp(-r * t)

        return if (model == ModelType.B76) {
            val f = max(spec.futures ?: s, 1e-6)
            val d1 = (ln(f / k) + 0.5 * vol * vol * t) / volSqrtT
            val d2 = d1 - volSqrtT
            val pdf = normPdf(d1)
            val price = if (spec.side == OptionSide.CE) {
                df * (f * normCdf(d1) - k * normCdf(d2))
            } else {
                df * (k * normCdf(-d2) - f * normCdf(-d1))
            }
            val delta = if (spec.side == OptionSide.CE) df * normCdf(d1) else -df * normCdf(-d1)
            val gamma = (df * pdf) / (f * volSqrtT)
            val thetaAnnual = -df * (f * pdf * vol) / (2.0 * sqrtT) + r * price
            val vegaAnnual = df * f * pdf * sqrtT
            val rhoAnnual = -t * price
            GreeksOut(price, delta, gamma, thetaAnnual / 365.0, vegaAnnual * 0.01, rhoAnnual * 0.01)
        } else {
            val dq = exp(-q * t)
            val d1 = (ln(s / k) + (r - q + 0.5 * vol * vol) * t) / volSqrtT
            val d2 = d1 - volSqrtT
            val pdf = normPdf(d1)
            val price = if (spec.side == OptionSide.CE) {
                s * dq * normCdf(d1) - k * df * normCdf(d2)
            } else {
                k * df * normCdf(-d2) - s * dq * normCdf(-d1)
            }
            val delta = if (spec.side == OptionSide.CE) dq * normCdf(d1) else -dq * normCdf(-d1)
            val gamma = (dq * pdf) / (s * volSqrtT)
            val thetaAnnual = if (spec.side == OptionSide.CE) {
                -(s * dq * pdf * vol) / (2.0 * sqrtT) - r * k * df * normCdf(d2) + q * s * dq * normCdf(d1)
            } else {
                -(s * dq * pdf * vol) / (2.0 * sqrtT) + r * k * df * normCdf(-d2) - q * s * dq * normCdf(-d1)
            }
            val vegaAnnual = s * dq * pdf * sqrtT
            val rhoAnnual = if (spec.side == OptionSide.CE) {
                k * t * df * normCdf(d2)
            } else {
                -k * t * df * normCdf(-d2)
            }
            GreeksOut(price, delta, gamma, thetaAnnual / 365.0, vegaAnnual * 0.01, rhoAnnual * 0.01)
        }
    }

    fun solveImpliedVol(marketPrice: Double, base: OptionSpec, model: ModelType): Double? {
        if (base.yearsToExpiry <= 0.0 || marketPrice <= 0.0) return null
        var low = 0.0001
        var high = 5.0
        var vol = 0.25

        repeat(100) {
            val out = priceAndGreeks(base.copy(vol = vol), model)
            val diff = out.price - marketPrice
            if (abs(diff) < 1e-6) return vol
            if (diff < 0.0) low = max(low, vol) else high = min(high, vol)

            val vegaUnit = out.vega1Pct * 100.0
            if (vegaUnit > 1e-7) {
                val cand = vol - diff / vegaUnit
                if (cand > low && cand < high) {
                    vol = cand
                    return@repeat
                }
            }
            vol = 0.5 * (low + high)
            if (high - low < 1e-6) return vol
        }
        return vol
    }

    fun simulateScenario(
        base: OptionSpec,
        model: ModelType,
        spotPctChange: Double,
        volAbsChange: Double,
        daysElapsed: Double,
        qty: Int = 1
    ): ScenarioOut {
        val orig = priceAndGreeks(base, model)
        val newS = max(0.01, base.spot * (1.0 + spotPctChange))
        val newF = base.futures?.let { max(0.01, it * (1.0 + spotPctChange)) }
        val newVol = max(0.0001, base.vol + volAbsChange)
        val newT = max(0.0, base.yearsToExpiry - (daysElapsed / 365.0))

        val shocked = priceAndGreeks(
            base.copy(spot = newS, futures = newF, vol = newVol, yearsToExpiry = newT),
            model
        )
        val ds = newS - base.spot
        val deltaImpact = orig.delta * ds
        val gammaImpact = 0.5 * orig.gamma * ds * ds
        val thetaImpact = orig.thetaPerDay * daysElapsed
        val vegaImpact = orig.vega1Pct * (volAbsChange * 100.0)
        val diff = shocked.price - orig.price

        return ScenarioOut(
            originalPrice = orig.price,
            newPrice = shocked.price,
            diffPrice = diff,
            deltaImpact = deltaImpact,
            gammaImpact = gammaImpact,
            thetaImpact = thetaImpact,
            vegaImpact = vegaImpact,
            estPnl = diff * qty
        )
    }

    fun calculateMwpl(freeFloatShares: Double, addv3mQty: Double): Double {
        val cap15 = 0.15 * freeFloatShares
        val cap65Addv = 65.0 * addv3mQty
        val floor10 = 0.10 * freeFloatShares
        return max(floor10, min(cap15, cap65Addv))
    }

    fun calculateOptionFutEq(
        side: OptionSide,
        spot: Double,
        strike: Double,
        repoRate: Double,
        prevDayVolAnnual: Double,
        yearsToExpiry: Double
    ): Double {
        if (spot <= 0.0 || strike <= 0.0 || prevDayVolAnnual <= 0.0 || yearsToExpiry <= 0.0) return 0.0
        val d1 = (ln(spot / strike) + (repoRate + 0.5 * prevDayVolAnnual * prevDayVolAnnual) * yearsToExpiry) /
            (prevDayVolAnnual * sqrt(yearsToExpiry))
        val nd1 = normCdf(d1)
        return if (side == OptionSide.CE) nd1 else (nd1 - 1.0)
    }
}
