
package mx.edu.uth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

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
    private EditText etBuscar;
    private Spinner spOrdenar;

    private String usuario;

    // Lista original recibida del servidor
    private List<Trayecto> listaOriginal = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_lista_trayectos);

        rvTrayectos = findViewById(R.id.rvTrayectos);
        progress = findViewById(R.id.progress);
        tvMensaje = findViewById(R.id.tvMensaje);
        etBuscar = findViewById(R.id.etBuscar);
        spOrdenar = findViewById(R.id.spOrdenar);

        rvTrayectos.setLayoutManager(new LinearLayoutManager(this));

        usuario = getIntent().getStringExtra("usuario");

        if (usuario == null) {
            usuario = "invitado";
        }

        // Configurar el selector de ordenamiento
        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(
                this,
                R.array.opciones_ordenamiento,
                android.R.layout.simple_spinner_item
        );

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        spOrdenar.setAdapter(adapter);

        // Detectar cuando se escribe en el buscador
        etBuscar.addTextChangedListener(new android.text.TextWatcher() {

            @Override
            public void beforeTextChanged(
                    CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(
                    CharSequence s, int start, int before, int count) {

                actualizarLista();
            }

            @Override
            public void afterTextChanged(android.text.Editable s) {
            }
        });

        // Detectar cambios en el ordenamiento
        spOrdenar.setOnItemSelectedListener(
                new android.widget.AdapterView.OnItemSelectedListener() {

                    @Override
                    public void onItemSelected(
                            android.widget.AdapterView<?> parent,
                            View view,
                            int position,
                            long id) {

                        actualizarLista();
                    }

                    @Override
                    public void onNothingSelected(
                            android.widget.AdapterView<?> parent) {
                    }
                });
    }

    @Override
    protected void onResume() {
        super.onResume();

        progress.setVisibility(View.VISIBLE);
        tvMensaje.setVisibility(View.GONE);

        cargarTrayectos();
    }

    // Consultar trayectos al servidor
    private void cargarTrayectos() {

        WebApiAdapter.getApiService()
                .getTrayectos(usuario)
                .enqueue(new Callback<TrayectoResponse>() {

                    @Override
                    public void onResponse(
                            @NonNull Call<TrayectoResponse> call,
                            @NonNull Response<TrayectoResponse> response) {

                        progress.setVisibility(View.GONE);

                        TrayectoResponse body = response.body();

                        if (response.isSuccessful()
                                && body != null
                                && body.isEncontrado()
                                && body.getTrayectos() != null) {

                            listaOriginal = new ArrayList<>(
                                    body.getTrayectos()
                            );

                            actualizarLista();

                        } else {

                            listaOriginal.clear();
                            rvTrayectos.setAdapter(null);

                            mostrarMensaje(
                                    "Aún no tienes trayectos registrados"
                            );
                        }
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<TrayectoResponse> call,
                            @NonNull Throwable t) {

                        progress.setVisibility(View.GONE);

                        mostrarMensaje(
                                "Sin conexión con el servidor"
                        );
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

    // Abrir mapa del trayecto seleccionado
    private void abrirTrayecto(Trayecto trayecto) {

        Intent intent = new Intent(
                this,
                MapaTrayectoActivity.class
        );

        intent.putExtra("usuario", usuario);
        intent.putExtra("trayecto", trayecto.getNombre());

        startActivity(intent);

        Toast.makeText(
                this,
                "Elegiste: " + trayecto.getNombre(),
                Toast.LENGTH_SHORT
        ).show();
    }
}
