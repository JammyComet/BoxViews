package com.example.boxview.modelo.remote

import com.example.boxview.BuildConfig
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object RetrofitService {
    val api: BoxViewApi by lazy {
        Retrofit.Builder().baseUrl(BuildConfig.API_URL)
            .addConverterFactory(GsonConverterFactory.create()).build().create(BoxViewApi::class.java)
    }
}
