package mx.edu.uth;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Bundle;
import android.os.Looper;
import android.os.SystemClock;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.Chronometer;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;

import java.util.Locale;

import mx.edu.uth.ws.WebApiAdapter;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class TrayectoActivity extends AppCompatActivity {
    private static final long INTERVALO_MS = 10000;

    private EditText etTrayecto;
    private Button btnCaptura;
    private Button btnPausar; // PAUSA

    private Chronometer chronometerTiempo;
    private TextView tvDistancia;
    private float distanciaTotalMetros = 0f;
    private Location ultimaUbicacion = null;

    private LocationRequest locationRequest;
    private LocationCallback locationCallback;
    private boolean capturando = false;
    private boolean pausado = false; // PAUSA
    private long tiempoPausado = 0; // PAUSA
    private int puntosEnviados = 0;

    private TextView tvUltimaCoordenada;
    private TextView tvEstado;

    private FusedLocationProviderClient clienteUbicacion;

    private String usuario;
    private String trayecto;

    private final ActivityResultLauncher<String[]> permisosLauncher =
            registerForActivityResult(new ActivityResultContracts.
                            RequestMultiplePermissions(),
                    resultado -> {
                        Boolean finaccess = resultado.get(Manifest.permission.ACCESS_FINE_LOCATION);
                        if (Boolean.TRUE.equals(finaccess)) {
                            iniciarCaptura();
                        } else {
                            Toast.makeText(this,
                                    "Se necesita el permiso de ubicación",
                                    Toast.LENGTH_LONG).show();
                        }
                    }
            );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_trayecto);

        etTrayecto = findViewById(R.id.etTrayecto);
        btnCaptura = findViewById(R.id.btnCaptura);
        btnPausar = findViewById(R.id.btnPausar); // PAUSA
        tvEstado = findViewById(R.id.tvEstado);
        tvUltimaCoordenada = findViewById(R.id.tvUltimaCoordenada);

        chronometerTiempo = findViewById(R.id.chronometerTiempo);
        tvDistancia = findViewById(R.id.tvDistancia);

        usuario = getIntent().getStringExtra("usuario");
        if (usuario == null) {
            usuario = "Invitado";
        }

        clienteUbicacion =
                LocationServices.getFusedLocationProviderClient(this);
        locationRequest = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY,
                INTERVALO_MS).setMinUpdateIntervalMillis(INTERVALO_MS / 2).build();
        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(@NonNull LocationResult locationResult) {
                if (pausado) return; // PAUSA: No registrar puntos mientras esté en pausa

                Location ubicacion = locationResult.getLastLocation();
                if (ubicacion != null) {
                    actualizarDistancia(ubicacion);
                    enviarCoordenada(
                            ubicacion.getLatitude(),
                            ubicacion.getLongitude());
                }
            }
        };

        btnCaptura.setOnClickListener(v -> {
            if (capturando) {
                detenerCaptura();
            } else {
                validarYComenzar();
            }
        });

        // PAUSA: Acción del botón Pausar / Reanudar
        btnPausar.setOnClickListener(v -> alternarPausa());

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (capturando) {
                    Toast.makeText(TrayectoActivity.this,
                            "Deten la captura antes de salir", Toast.LENGTH_SHORT).show();
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });
    }

    private void validarYComenzar() {
        trayecto = etTrayecto.getText().toString().trim();
        if (trayecto.isEmpty()) {
            etTrayecto.setError("Escribe el nombre del trayecto");
            return;
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            iniciarCaptura();
        } else {
            permisosLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
        }
    }

    @SuppressLint("MissingPermission")
    private void iniciarCaptura() {
        clienteUbicacion.requestLocationUpdates(locationRequest, locationCallback, Looper.getMainLooper());

        capturando = true;
        pausado = false; // PAUSA
        tiempoPausado = 0; // PAUSA
        puntosEnviados = 0;

        distanciaTotalMetros = 0f;
        ultimaUbicacion = null;
        tvDistancia.setText("Distancia: 0 m");
        chronometerTiempo.setBase(SystemClock.elapsedRealtime());
        chronometerTiempo.start();

        etTrayecto.setEnabled(false);
        btnCaptura.setText("Detener Captura");
        btnPausar.setEnabled(true); // PAUSA: Activar botón
        btnPausar.setText("Pausar"); // PAUSA
        tvEstado.setText("Capturando.. esperando la primera coordenada");
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    // PAUSA: Método para pausar o reanudar cronómetro y captura
    private void alternarPausa() {
        if (!capturando) return;

        if (!pausado) {
            tiempoPausado = SystemClock.elapsedRealtime() - chronometerTiempo.getBase();
            chronometerTiempo.stop();
            pausado = true;
            ultimaUbicacion = null; // Evita sumar salto de distancia al reanudar
            btnPausar.setText("Reanudar");
            tvEstado.setText("Captura en pausa. Puntos enviados: " + puntosEnviados);
        } else {
            chronometerTiempo.setBase(SystemClock.elapsedRealtime() - tiempoPausado);
            chronometerTiempo.start();
            pausado = false;
            btnPausar.setText("Pausar");
            tvEstado.setText("Capturando... puntos enviados: " + puntosEnviados);
        }
    }

    private void detenerCaptura() {
        clienteUbicacion.removeLocationUpdates(locationCallback);
        capturando = false;
        pausado = false; // PAUSA

        chronometerTiempo.stop();

        etTrayecto.setEnabled(true);
        btnCaptura.setText("Iniciar Captura");
        btnPausar.setEnabled(false); // PAUSA: Desactivar botón
        btnPausar.setText("Pausar"); // PAUSA
        tvEstado.setText("Captura detenida. Puntos enviados: " + puntosEnviados);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    private void actualizarDistancia(Location nuevaUbicacion) {
        if (ultimaUbicacion != null) {
            float metros = ultimaUbicacion.distanceTo(nuevaUbicacion);
            if (metros >= 2.0f) {
                distanciaTotalMetros += metros;
            }
        }
        ultimaUbicacion = nuevaUbicacion;

        if (distanciaTotalMetros < 1000) {
            tvDistancia.setText(String.format(Locale.US, "Distancia: %.0f m", distanciaTotalMetros));
        } else {
            tvDistancia.setText(String.format(Locale.US, "Distancia: %.2f km", distanciaTotalMetros / 1000f));
        }
    }

    private void enviarCoordenada(double latitud, double longitud) {
        tvUltimaCoordenada.setText(String.format(Locale.US, "Última: %.7f, %.7f",
                latitud, longitud));

        WebApiAdapter.getApiService()
                .guardarCoordenada(usuario, trayecto, latitud, longitud)
                .enqueue(new Callback<CoordenadaResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<CoordenadaResponse> call,
                                           @NonNull Response<CoordenadaResponse> response) {
                        CoordenadaResponse body = response.body();
                        if (response.isSuccessful() && body != null && body.isGuardado()) {
                            puntosEnviados++;
                            tvEstado.setText("Capturando... puntos enviados: " + puntosEnviados);
                        } else {
                            tvEstado.setText("El servidor respondió con error (" + response.code() + ")");
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<CoordenadaResponse> call, @NonNull Throwable t) {
                        tvEstado.setText("Sin conexión, se reintentará con la siguiente coordenada");
                    }
                });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (capturando) {
            clienteUbicacion.removeLocationUpdates(locationCallback);
        }
    }
}