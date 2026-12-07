package com.example.redvecinalactiva;

import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.Multipart;
import retrofit2.http.POST;
import retrofit2.http.Part;
import retrofit2.http.Streaming;
import retrofit2.http.Url;

/**
 * Describe los endpoints de la API. Retrofit arma las peticiones HTTP a partir de esto.
 * La ruta es relativa a ApiConfig.BASE_URL.
 */
public interface ApiService {

    @POST("register.php")
    Call<AuthResponse> register(@Body AuthRequest body);

    @POST("login.php")
    Call<AuthResponse> login(@Body AuthRequest body);

    // Endpoints protegidos: el token de sesión viaja en el encabezado X-Auth-Token
    @POST("create_report.php")
    Call<ReportResponse> createReport(@Header("X-Auth-Token") String token, @Body ReportRequest body);

    @POST("validate_report.php")
    Call<ReportResponse> validateReport(@Header("X-Auth-Token") String token, @Body ValidationRequest body);

    @POST("update_status.php")
    Call<ReportResponse> updateStatus(@Header("X-Auth-Token") String token, @Body StatusRequest body);

    @GET("list_reports.php")
    Call<ReportsListResponse> listReports(@Header("X-Auth-Token") String token);

    // Subida de la foto como multipart/form-data: un campo de texto + el archivo
    @Multipart
    @POST("upload_photo.php")
    Call<ReportResponse> uploadPhoto(@Header("X-Auth-Token") String token,
                                     @Part("client_uuid") RequestBody clientUuid,
                                     @Part MultipartBody.Part photo);

    // Descarga de una foto (URL completa). @Streaming evita cargar todo el archivo en memoria.
    @Streaming
    @GET
    Call<ResponseBody> downloadPhoto(@Url String url);
}