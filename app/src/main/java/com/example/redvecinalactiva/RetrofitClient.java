package com.example.redvecinalactiva;

import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/** Crea (una sola vez) el cliente de Retrofit con conversión automática JSON <-> Java. */
public class RetrofitClient {

    private static ApiService service;

    private RetrofitClient() {
    }

    public static ApiService getApi() {
        if (service == null) {
            Retrofit retrofit = new Retrofit.Builder()
                    .baseUrl(ApiConfig.BASE_URL)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();
            service = retrofit.create(ApiService.class);
        }
        return service;
    }
}