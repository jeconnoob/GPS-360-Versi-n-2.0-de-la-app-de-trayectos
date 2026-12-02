package mx.edu.uth;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Bundle;
import android.os.Looper;
import android.os.SystemClock; // NUEVO
import android.view.WindowManager;
import android.widget.Button;
import android.widget.Chronometer; // NUEVO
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

    // NUEVO: Vistas y variables para cronómetro y distancia
    private Chronometer chronometerTiempo;
    private TextView tvDistancia;
    private float distanciaTotalMetros = 0f;
    private Location ultimaUbicacion = null;

    private LocationRequest locationRequest;
    private LocationCallback locationCallback;
    private boolean capturando = false;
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
        tvEstado = findViewById(R.id.tvEstado);
        tvUltimaCoordenada = findViewById(R.id.tvUltimaCoordenada);

        // NUEVO: Enlazar cronómetro y distancia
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
                Location ubicacion = locationResult.getLastLocation();
                if (ubicacion != null) {
                    actualizarDistancia(ubicacion); // NUEVO: Sumar distancia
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
        puntosEnviados = 0;

        // NUEVO: Reiniciar e iniciar cronómetro y distancia
        distanciaTotalMetros = 0f;
        ultimaUbicacion = null;
        tvDistancia.setText("Distancia: 0 m");
        chronometerTiempo.setBase(SystemClock.elapsedRealtime());
        chronometerTiempo.start();

        etTrayecto.setEnabled(false);
        btnCaptura.setText("Detener Captura");
        tvEstado.setText("Capturando.. esperando la primera coordenada");
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    private void detenerCaptura() {
        clienteUbicacion.removeLocationUpdates(locationCallback);
        capturando = false;

        // NUEVO: Detener cronómetro
        chronometerTiempo.stop();

        etTrayecto.setEnabled(true);
        btnCaptura.setText("Iniciar Captura");
        tvEstado.setText("Captura detenida. Puntos enviados: " + puntosEnviados);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    // NUEVO: Método para calcular y mostrar la distancia recorrida
    private void actualizarDistancia(Location nuevaUbicacion) {
        if (ultimaUbicacion != null) {
            float metros = ultimaUbicacion.distanceTo(nuevaUbicacion);
            if (metros >= 2.0f) { // Evita sumar ruido cuando el teléfono está quieto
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