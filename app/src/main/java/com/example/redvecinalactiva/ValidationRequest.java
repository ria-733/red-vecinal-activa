package com.example.redvecinalactiva;

import com.google.gson.annotations.SerializedName;

/** JSON que se envía a validate_report.php (y se guarda como payload en la cola). */
public class ValidationRequest {

    @SerializedName("client_uuid")
    private final String clientUuid;
    private final String type;

    public ValidationRequest(String clientUuid, String type) {
        this.clientUuid = clientUuid;
        this.type = type;
    }
}