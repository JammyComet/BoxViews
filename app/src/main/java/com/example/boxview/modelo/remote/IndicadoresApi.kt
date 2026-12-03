package com.example.boxview.modelo.remote

import java.math.BigDecimal
import java.math.RoundingMode
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path

// Respuesta de Frankfurter para un par de monedas.
data class TipoCambioIndicador(
    val date: String?,
    val base: String?,
    val quote: String?,
    val rate: BigDecimal?
)

data class CotizacionMoneda(val fecha: String, val valor: BigDecimal)

interface IndicadoresApi {
    @GET("v2/rate/{moneda}/clp")
    suspend fun consultar(@Path("moneda") moneda: String): TipoCambioIndicador
}

object RetrofitIndicadores {
    val api: IndicadoresApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.frankfurter.dev/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(IndicadoresApi::class.java)
    }

    suspend fun consultarTipoCambio(moneda: String): CotizacionMoneda {
        require(moneda == "USD" || moneda == "EUR")
        val respuesta = api.consultar(moneda.lowercase())
        val valor = requireNotNull(respuesta.rate)
        val fecha = requireNotNull(respuesta.date)
        require(respuesta.base.equals(moneda, ignoreCase = true))
        require(respuesta.quote.equals("CLP", ignoreCase = true))
        require(fecha.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")))
        require(valor.signum() > 0 && valor <= BigDecimal("100000"))
        val tasa = valor.setScale(6, RoundingMode.HALF_UP).stripTrailingZeros()
        require(tasa.signum() > 0)
        return CotizacionMoneda(fecha, tasa)
    }
}
