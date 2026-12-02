package com.example.boxview.remoto
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

data class ValorIndicador(val fecha: String, val valor: Double)
data class SerieIndicador(val serie: List<ValorIndicador>)
interface IndicadorExternoApi {
    @GET("api/dolar") suspend fun dolar(): SerieIndicador
}
class IndicadorExternoRepository(crearApi: () -> IndicadorExternoApi = {
    Retrofit.Builder().baseUrl("https://mindicador.cl/")
        .client(OkHttpClient.Builder().callTimeout(10, TimeUnit.SECONDS).build())
        .addConverterFactory(GsonConverterFactory.create()).build().create(IndicadorExternoApi::class.java)
}) {
    private val api by lazy(crearApi)
    suspend fun dolar(): ValorIndicador = seleccionarIndicador(api.dolar().serie)
}
fun seleccionarIndicador(serie: List<ValorIndicador>): ValorIndicador = serie
    .filter { it.fecha.isNotBlank() && it.valor.isFinite() && it.valor > 0 }.maxByOrNull { it.fecha }
    ?: error("No hay indicadores disponibles")
