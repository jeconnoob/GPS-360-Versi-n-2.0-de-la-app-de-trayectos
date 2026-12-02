package mx.edu.uth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.DividerItemDecoration;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import mx.edu.uth.adapters.TrayectoAdapter;
import mx.edu.uth.dto.Trayecto;
import mx.edu.uth.dto.TrayectoResponse;
import mx.edu.uth.ws.WebApiAdapter;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ListaTrayectosActivity extends AppCompatActivity {
    private RecyclerView rvTrayectos;
    private ProgressBar progress;
    private TextView tvMensaje;
    private String usuario;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_lista_trayectos);

        rvTrayectos = findViewById(R.id.rvTrayectos);
        progress = findViewById(R.id.progress);
        tvMensaje = findViewById(R.id.tvMensaje);

        rvTrayectos.setLayoutManager(new LinearLayoutManager(this));
        rvTrayectos.addItemDecoration(new DividerItemDecoration(this, DividerItemDecoration.VERTICAL));

        usuario = getIntent().getStringExtra("usuario");
        if (usuario == null) usuario = "invitado";
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (progress != null) {
            progress.setVisibility(View.VISIBLE);
        }
        if (tvMensaje != null) {
            tvMensaje.setVisibility(View.GONE);
        }
        cargarTrayectos();
    }

    private void cargarTrayectos() {
        WebApiAdapter.getApiService()
                .getTrayectos(usuario)
                .enqueue(new Callback<TrayectoResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<TrayectoResponse> call,
                                           @NonNull Response<TrayectoResponse> response) {
                        progress.setVisibility(View.GONE);
                        TrayectoResponse body = response.body();

                        if (response.isSuccessful() && body != null && body.isEncontrado()) {
                            rvTrayectos.setAdapter(new TrayectoAdapter(body.getTrayectos(),
                                    trayecto -> abrirTrayecto(trayecto)));

                        } else {
                            mostrarMensaje("Aún no tienes trayectos registrados");
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<TrayectoResponse> call, @NonNull Throwable t) {
                        progress.setVisibility(View.GONE);
                        mostrarMensaje("Sin conexión con el servidor");
                    }
                });
    }

    // Buscar y ordenar trayectos
    private void actualizarLista() {

        List<Trayecto> listaFiltrada = new ArrayList<>();

        String busqueda = etBuscar.getText()
                .toString()
                .trim()
                .toLowerCase(Locale.ROOT);

        // Filtrar por nombre
        for (Trayecto trayecto : listaOriginal) {

            if (trayecto.getNombre() != null
                    && trayecto.getNombre()
                    .toLowerCase(Locale.ROOT)
                    .contains(busqueda)) {

                listaFiltrada.add(trayecto);
            }
        }

        // Ordenar por fecha
        if (spOrdenar.getSelectedItemPosition() == 0) {

            // Más recientes primero
            Collections.sort(listaFiltrada,
                    (t1, t2) -> compararFechas(
                            t2.getFecha_creacion(),
                            t1.getFecha_creacion()
                    ));

        } else {

            // Más antiguos primero
            Collections.sort(listaFiltrada,
                    (t1, t2) -> compararFechas(
                            t1.getFecha_creacion(),
                            t2.getFecha_creacion()
                    ));
        }

        // Mostrar resultados
        if (listaFiltrada.isEmpty()) {

            rvTrayectos.setAdapter(null);

            if (listaOriginal.isEmpty()) {
                mostrarMensaje("Aún no tienes trayectos registrados");
            } else {
                mostrarMensaje("No se encontraron trayectos");
            }

        } else {

            tvMensaje.setVisibility(View.GONE);
            rvTrayectos.setVisibility(View.VISIBLE);

            TrayectoAdapter adapter = new TrayectoAdapter(
                    listaFiltrada,
                    trayecto -> abrirTrayecto(trayecto)
            );

            rvTrayectos.setAdapter(adapter);
        }
    }

    // Comparar fechas
    private int compararFechas(String fecha1, String fecha2) {

        Date f1 = convertirFecha(fecha1);
        Date f2 = convertirFecha(fecha2);

        if (f1 == null && f2 == null) return 0;
        if (f1 == null) return 1;
        if (f2 == null) return -1;

        return f1.compareTo(f2);
    }

    // Convertir fecha del servidor
    private Date convertirFecha(String fecha) {

        if (fecha == null) return null;

        try {

            SimpleDateFormat formato = new SimpleDateFormat(
                    "yyyy-MM-dd HH:mm:ss",
                    Locale.US
            );

            formato.setLenient(false);

            return formato.parse(fecha);

        } catch (ParseException e) {

            return null;
        }
    }

    private void mostrarMensaje(String texto) {
        tvMensaje.setText(texto);
        tvMensaje.setVisibility(View.VISIBLE);
    }
// lleva los datos el mapa trayecto activity
    private void abrirTrayecto(Trayecto trayecto) {
        Intent intent = new Intent(this, MapaTrayectoActivity.class);
        intent.putExtra("usuario", usuario);                   // Envía el usuario actual
        intent.putExtra("trayecto", trayecto.getNombre());     // Envía el nombre del trayecto elegido
        startActivity(intent);
        Toast.makeText(this, "Elegiste: " + trayecto.getNombre(), Toast.LENGTH_SHORT).show();
    }
}
