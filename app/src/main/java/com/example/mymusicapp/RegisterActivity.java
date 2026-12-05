package com.example.mymusicapp;

import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;

public class RegisterActivity extends AppCompatActivity {

    private EditText edtRegEmail, edtRegPassword, edtRegConfirm;
    private Button btnRegister;
    private FirebaseAuth mAuth;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_register);

        mAuth = FirebaseAuth.getInstance();

        edtRegEmail = findViewById(R.id.edtRegEmail);
        edtRegPassword = findViewById(R.id.edtRegPassword);
        edtRegConfirm = findViewById(R.id.edtRegConfirm);
        btnRegister = findViewById(R.id.btnRegister);

        findViewById(R.id.tvGoLogin).setOnClickListener(v -> finish());

        btnRegister.setOnClickListener(v -> registerUser());
    }

    private void registerUser() {
        String email = edtRegEmail.getText().toString().trim();
        String password = edtRegPassword.getText().toString().trim();
        String confirm = edtRegConfirm.getText().toString().trim();

        if (TextUtils.isEmpty(email) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            edtRegEmail.setError("Vui lòng nhập Email hợp lệ.");
            edtRegEmail.requestFocus();
            return;
        }
        if (password.length() < 6) {
            edtRegPassword.setError("Mật khẩu phải từ 6 ký tự trở lên.");
            edtRegPassword.requestFocus();
            return;
        }
        if (!password.equals(confirm)) {
            edtRegConfirm.setError("Mật khẩu xác nhận không khớp.");
            edtRegConfirm.requestFocus();
            return;
        }

        btnRegister.setEnabled(false);
        mAuth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    btnRegister.setEnabled(true);
                    if (task.isSuccessful()) {
                        Toast.makeText(this, "Đăng ký thành công.", Toast.LENGTH_SHORT).show();
                        finish(); //Quay về màn hình đăng nhập
                    } else {
                        String err = (task.getException() != null)
                                ? task.getException().getMessage() : "Đăng ký thất bại.";
                        Toast.makeText(this, "Lỗi: " + err, Toast.LENGTH_SHORT).show();
                    }
                });
    }
}
