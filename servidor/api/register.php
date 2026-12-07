<?php
require 'config.php';

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    respond(405, ['success' => false, 'message' => 'Metodo no permitido']);
}

$in = json_input();
$name     = trim($in['name'] ?? '');
$email    = strtolower(trim($in['email'] ?? ''));
$password = $in['password'] ?? '';

// Validaciones
if ($name === '' || $email === '' || $password === '') {
    respond(400, ['success' => false, 'message' => 'Nombre, correo y contrasena son obligatorios']);
}
if (!filter_var($email, FILTER_VALIDATE_EMAIL)) {
    respond(400, ['success' => false, 'message' => 'Correo no valido']);
}
if (strlen($password) < 6) {
    respond(400, ['success' => false, 'message' => 'La contrasena debe tener al menos 6 caracteres']);
}

try {
    // Correo repetido?
    $stmt = $pdo->prepare('SELECT id FROM users WHERE email = ?');
    $stmt->execute([$email]);
    if ($stmt->fetch()) {
        respond(409, ['success' => false, 'message' => 'Ese correo ya esta registrado']);
    }

    // Nunca se guarda la contrasena en texto plano: se guarda su hash.
    $hash = password_hash($password, PASSWORD_DEFAULT);
    $stmt = $pdo->prepare('INSERT INTO users (name, email, password_hash) VALUES (?, ?, ?)');
    $stmt->execute([$name, $email, $hash]);
    $userId = (int)$pdo->lastInsertId();

    // Primera sesión: el token viaja a la app, en la base solo se guarda su huella SHA-256
    $token = bin2hex(random_bytes(32)); // 64 caracteres
    $pdo->prepare('INSERT INTO sessions (user_id, token_hash) VALUES (?, ?)')
        ->execute([$userId, hash('sha256', $token)]);

    respond(201, [
        'success' => true,
        'message' => 'Usuario registrado',
        'token'   => $token,
        'user'    => [
            'id'    => $userId,
            'name'  => $name,
            'email' => $email,
            'role'  => 'USER',
        ],
    ]);
} catch (PDOException $e) {
    respond(500, ['success' => false, 'message' => 'Error del servidor']);
}