package com.example.redvecinalactiva;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/** Respuesta de list_reports.php. */
public class ReportsListResponse {

    public boolean success;
    public String message;
    public int count;
    public List<ServerReport> reports;

    public static class ServerReport {
        public int id;
        @SerializedName("client_uuid")
        public String clientUuid;
        @SerializedName("user_id")
        public int userId;
        public String author;
        public String category;
        public String description;
        @SerializedName("report_date")
        public String reportDate;
        public double latitude;
        public double longitude;
        @SerializedName("photo_url")
        public String photoUrl;
        public String status;
        @SerializedName("useful_count")
        public int usefulCount;
        @SerializedName("useful_by_me")
        public boolean usefulByMe;
        @SerializedName("resolved_count")
        public int resolvedCount;
        @SerializedName("resolved_by_me")
        public boolean resolvedByMe;
    }
}