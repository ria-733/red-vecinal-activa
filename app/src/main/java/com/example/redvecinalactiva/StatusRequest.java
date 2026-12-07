package com.example.redvecinalactiva;

import com.google.gson.annotations.SerializedName;

/** JSON que se envía a update_status.php (y se guarda como payload en la cola). */
public class StatusRequest {

    @SerializedName("client_uuid")
    private final String clientUuid;
    private final String status;

    public StatusRequest(String clientUuid, String status) {
        this.clientUuid = clientUuid;
        this.status = status;
    }
}