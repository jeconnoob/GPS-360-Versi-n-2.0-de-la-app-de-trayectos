
package mx.edu.uth.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import mx.edu.uth.R;
import mx.edu.uth.dto.Trayecto;

public class TrayectoAdapter extends RecyclerView.Adapter<TrayectoAdapter.TrayectoViewHolder> {

    public interface OnTrayectoClickListener {
        void onTrayectoClick(Trayecto trayecto);
    }

    private final List<Trayecto> trayectos;
    private final OnTrayectoClickListener listener;

    public TrayectoAdapter(List<Trayecto> trayectos, OnTrayectoClickListener listener) {
        this.trayectos = trayectos;
        this.listener = listener;
    }

    static class TrayectoViewHolder extends RecyclerView.ViewHolder {

        TextView tvNombre;
        TextView tvFecha;
        TextView tvPuntos;
        TextView tvHora;

        TrayectoViewHolder(@NonNull View itemView) {
            super(itemView);

            tvNombre = itemView.findViewById(R.id.tvNombre);
            tvFecha = itemView.findViewById(R.id.tvFecha);
            tvPuntos = itemView.findViewById(R.id.tvPuntos);
            tvHora = itemView.findViewById(R.id.tvHora);
        }
    }

    @NonNull
    @Override
    public TrayectoViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {

        View vista = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_trayecto, parent, false);

        return new TrayectoViewHolder(vista);
    }

    @Override
    public void onBindViewHolder(@NonNull TrayectoViewHolder holder, int position) {

        Trayecto trayecto = trayectos.get(position);

        // Nombre del recorrido
        holder.tvNombre.setText(trayecto.getNombre());

        // Cantidad de puntos
        int puntos = trayecto.getPuntos();

        if (puntos == 1) {
            holder.tvPuntos.setText("1 punto registrado");
        } else {
            holder.tvPuntos.setText(puntos + " puntos registrados");
        }

        // Formatear fecha y hora
        mostrarFechaHora(holder, trayecto.getFecha_creacion());

        // Abrir mapa al seleccionar la tarjeta
        holder.itemView.setOnClickListener(view -> {
            if (listener != null) {
                listener.onTrayectoClick(trayecto);
            }
        });
    }

    private void mostrarFechaHora(TrayectoViewHolder holder, String fechaOriginal) {

        if (fechaOriginal == null || fechaOriginal.trim().isEmpty()) {
            holder.tvFecha.setText("Fecha no disponible");
            holder.tvHora.setText("");
            return;
        }

        try {
            SimpleDateFormat formatoOriginal =
                    new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);

            formatoOriginal.setLenient(false);

            Date fecha = formatoOriginal.parse(fechaOriginal);

            if (fecha != null) {

                SimpleDateFormat formatoFecha =
                        new SimpleDateFormat("d 'de' MMMM 'de' yyyy",
                                new Locale("es", "MX"));

                SimpleDateFormat formatoHora =
                        new SimpleDateFormat("HH:mm", Locale.US);

                holder.tvFecha.setText(formatoFecha.format(fecha));
                holder.tvHora.setText(formatoHora.format(fecha) + " h");

            }

        } catch (ParseException e) {

            holder.tvFecha.setText(fechaOriginal);
            holder.tvHora.setText("");
        }
    }

    @Override
    public int getItemCount() {
        return trayectos.size();
    }
}
