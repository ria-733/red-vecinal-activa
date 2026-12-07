package com.example.redvecinalactiva;

import com.google.gson.annotations.SerializedName;

/** Respuesta de create_report, validate_report, update_status y upload_photo (misma forma). */
public class ReportResponse {

    public boolean success;
    public String message;
    public Report report;

    public static class Report {
        public int id;
        @SerializedName("client_uuid")
        public String clientUuid;
        public String status;
        @SerializedName("useful_count")
        public int usefulCount;
        @SerializedName("resolved_count")
        public int resolvedCount;
        @SerializedName("photo_url")
        public String photoUrl;
    }
}