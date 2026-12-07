package com.example.redvecinalactiva;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Conecta la lista de ReportItem con las tarjetas (item_report.xml) del RecyclerView. */
public class ReportAdapter extends RecyclerView.Adapter<ReportAdapter.ViewHolder> {

    public interface OnReportClickListener {
        void onReportClick(ReportItem item);
    }

    private final List<ReportItem> items = new ArrayList<>();
    private final int currentUserId;
    private final OnReportClickListener clickListener;

    public ReportAdapter(int currentUserId, OnReportClickListener clickListener) {
        this.currentUserId = currentUserId;
        this.clickListener = clickListener;
    }

    public void setItems(List<ReportItem> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    // También la usa la pantalla de detalle para colorear el estado
    public static int colorDeEstado(String status) {
        if ("RESUELTO".equals(status)) {
            return Color.parseColor("#2E7D32");
        } else if ("EN_PROCESO".equals(status)) {
            return Color.parseColor("#B26A00");
        }
        return Color.parseColor("#B3261E"); // ABIERTO
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_report, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ReportItem item = items.get(position);

        holder.tvCategoria.setText(item.category);
        holder.tvEstado.setText(item.status);
        holder.tvEstado.setTextColor(colorDeEstado(item.status));
        holder.tvDescripcion.setText(item.description);

        String autor;
        if (item.userId == currentUserId) {
            autor = "Tú";
        } else if (item.authorName != null && !item.authorName.isEmpty()) {
            autor = item.authorName;
        } else {
            autor = "Vecino";
        }
        String fecha = (item.reportDate != null && item.reportDate.length() >= 16)
                ? item.reportDate.substring(0, 16) : item.reportDate;

        String meta = autor + " · " + fecha + " · " + item.usefulCount + " útil · "
                + item.resolvedCount + " resuelto";
        if (item.distanceKm >= 0) {
            meta += String.format(Locale.US, " · a %.1f km", item.distanceKm);
        }
        holder.tvMeta.setText(meta);

        // Indicador de sincronización
        if (AppConstants.SYNC_PENDING.equals(item.syncStatus)) {
            holder.tvSync.setText("Pendiente de enviar al servidor");
            holder.tvSync.setVisibility(View.VISIBLE);
        } else if (AppConstants.SYNC_ERROR.equals(item.syncStatus)) {
            holder.tvSync.setText("El servidor rechazó este reporte");
            holder.tvSync.setVisibility(View.VISIBLE);
        } else {
            holder.tvSync.setVisibility(View.GONE);
        }

        holder.itemView.setOnClickListener(v -> {
            if (clickListener != null) {
                clickListener.onReportClick(item);
            }
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvCategoria;
        final TextView tvEstado;
        final TextView tvDescripcion;
        final TextView tvMeta;
        final TextView tvSync;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvCategoria = itemView.findViewById(R.id.tvItemCategoria);
            tvEstado = itemView.findViewById(R.id.tvItemEstado);
            tvDescripcion = itemView.findViewById(R.id.tvItemDescripcion);
            tvMeta = itemView.findViewById(R.id.tvItemMeta);
            tvSync = itemView.findViewById(R.id.tvItemSync);
        }
    }
}