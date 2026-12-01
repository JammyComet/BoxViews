package com.example.boxview.remoto

import com.example.boxview.BuildConfig
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient

/** Aísla las peticiones Retrofit del ViewModel y de los componentes Compose. */
class CatalogoServidorRepository {
    private val cliente = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .callTimeout(20, TimeUnit.SECONDS)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    fun conectar(direccion: String): Pair<String, BoxViewApi> {
        val url = ServidorUrl.normalizar(direccion, permitirHttpLocal = BuildConfig.DEBUG)
        val api = Retrofit.Builder()
            .baseUrl(url)
            .client(cliente)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(BoxViewApi::class.java)
        return url to api
    }
}
