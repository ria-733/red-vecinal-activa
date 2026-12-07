package com.example.redvecinalactiva;

import com.google.gson.annotations.SerializedName;

/** JSON que se envía a create_report.php. También es el "payload" guardado en la cola local. */
public class ReportRequest {

    @SerializedName("client_uuid")
    private final String clientUuid;
    private final String category;
    private final String description;
    @SerializedName("report_date")
    private final String reportDate;
    private final double latitude;
    private final double longitude;

    public ReportRequest(String clientUuid, String category, String description,
                         String reportDate, double latitude, double longitude) {
        this.clientUuid = clientUuid;
        this.category = category;
        this.description = description;
        this.reportDate = reportDate;
        this.latitude = latitude;
        this.longitude = longitude;
    }
}