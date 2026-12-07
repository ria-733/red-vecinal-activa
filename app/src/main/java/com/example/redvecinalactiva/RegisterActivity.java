package com.example.redvecinalactiva;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class RegisterActivity extends AppCompatActivity {

    private EditText etNombre;
    private EditText etEmail;
    private EditText etPassword;
    private EditText etConfirmar;
    private Button btnRegistrar;
    private ProgressBar progress;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        etNombre = findViewById(R.id.etNombre);
        etEmail = findViewById(R.id.etEmailReg);
        etPassword = findViewById(R.id.etPasswordReg);
        etConfirmar = findViewById(R.id.etConfirmar);
        btnRegistrar = findViewById(R.id.btnRegistrar);
        progress = findViewById(R.id.progressRegistro);
        TextView tvIrLogin = findViewById(R.id.tvIrLogin);

        btnRegistrar.setOnClickListener(v -> intentarRegistro());
        tvIrLogin.setOnClickListener(v -> finish()); // vuelve a la pantalla de login
    }

    private void intentarRegistro() {
        String nombre = etNombre.getText().toString().trim();
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString();
        String confirmar = etConfirmar.getText().toString();

        if (nombre.isEmpty()) {
            etNombre.setError("Escribe tu nombre");
            etNombre.requestFocus();
            return;
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.setError("Escribe un correo válido");
            etEmail.requestFocus();
            return;
        }
        if (password.length() < 6) {
            etPassword.setError("Mínimo 6 caracteres");
            etPassword.requestFocus();
            return;
        }
        if (!password.equals(confirmar)) {
            etConfirmar.setError("Las contraseñas no coinciden");
            etConfirmar.requestFocus();
            return;
        }

        mostrarCargando(true);

        RetrofitClient.getApi().register(new AuthRequest(nombre, email, password))
                .enqueue(new Callback<AuthResponse>() {
                    @Override
                    public void onResponse(Call<AuthResponse> call, Response<AuthResponse> response) {
                        mostrarCargando(false);

                        if (response.isSuccessful() && response.body() != null
                                && response.body().success) {
                            // El registro devuelve token: entra directo a la app
                            SessionHelper.startSession(RegisterActivity.this, response.body());
                            Intent intent = new Intent(RegisterActivity.this, MainActivity.class);
                            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                            startActivity(intent);
                            finish();
                        } else {
                            AuthResponse error = response.isSuccessful()
                                    ? response.body()
                                    : AuthResponse.fromError(response.errorBody());
                            String msg = (error != null && error.message != null)
                                    ? error.message : "No se pudo registrar";
                            Toast.makeText(RegisterActivity.this, msg, Toast.LENGTH_LONG).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<AuthResponse> call, Throwable t) {
                        mostrarCargando(false);
                        Toast.makeText(RegisterActivity.this,
                                "Sin conexión con el servidor. Revisa XAMPP y la red.",
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void mostrarCargando(boolean cargando) {
        progress.setVisibility(cargando ? View.VISIBLE : View.GONE);
        btnRegistrar.setEnabled(!cargando);
    }
}