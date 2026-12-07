<?php
require 'config.php';

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    respond(405, ['success' => false, 'message' => 'Metodo no permitido']);
}

$in = json_input();
$email    = strtolower(trim($in['email'] ?? ''));
$password = $in['password'] ?? '';

if ($email === '' || $password === '') {
    respond(400, ['success' => false, 'message' => 'Correo y contrasena son obligatorios']);
}

try {
    $stmt = $pdo->prepare('SELECT id, name, email, role, password_hash FROM users WHERE email = ?');
    $stmt->execute([$email]);
    $user = $stmt->fetch();

    // Mismo mensaje si falla el correo o la contrasena (no dar pistas).
    if (!$user || !password_verify($password, $user['password_hash'])) {
        respond(401, ['success' => false, 'message' => 'Correo o contrasena incorrectos']);
    }

    // Se limpian las sesiones vencidas de esta cuenta (más de 30 días)...
    $pdo->prepare('DELETE FROM sessions WHERE user_id = ? AND created_at < (NOW() - INTERVAL 30 DAY)')
        ->execute([$user['id']]);

    // ...y se AGREGA una sesión nueva sin cerrar las que ya existan (celular, emulador, Postman)
    $token = bin2hex(random_bytes(32));
    $pdo->prepare('INSERT INTO sessions (user_id, token_hash) VALUES (?, ?)')
        ->execute([$user['id'], hash('sha256', $token)]);

    respond(200, [
        'success' => true,
        'message' => 'Inicio de sesion correcto',
        'token'   => $token,
        'user'    => [
            'id'    => (int)$user['id'],
            'name'  => $user['name'],
            'email' => $user['email'],
            'role'  => $user['role'],
        ],
    ]);
} catch (PDOException $e) {
    respond(500, ['success' => false, 'message' => 'Error del servidor']);
}