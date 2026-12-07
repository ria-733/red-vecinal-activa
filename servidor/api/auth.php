<?php
// Autenticación por token. Los endpoints protegidos hacen: $user = require_auth($pdo);
require_once 'config.php';

function require_auth($pdo) {
    // La app manda el token en el encabezado X-Auth-Token
    $token = $_SERVER['HTTP_X_AUTH_TOKEN'] ?? '';
    if ($token === '') {
        respond(401, ['success' => false, 'message' => 'Falta el token de sesión']);
    }

    // En la base solo existe la huella del token; se compara contra la huella del que llegó
    $hash = hash('sha256', $token);

    try {
        // La sesión vale 30 días desde que se creó
        $stmt = $pdo->prepare(
            'SELECT u.id, u.name, u.email, u.role
             FROM sessions s
             JOIN users u ON u.id = s.user_id
             WHERE s.token_hash = ? AND s.created_at > (NOW() - INTERVAL 30 DAY)'
        );
        $stmt->execute([$hash]);
        $user = $stmt->fetch();
    } catch (PDOException $e) {
        respond(500, ['success' => false, 'message' => 'Error del servidor (¿falta la tabla sessions? Ejecuta schema_sessions.sql)']);
    }

    if (!$user) {
        respond(401, ['success' => false, 'message' => 'Sesión no válida o vencida, inicia sesión de nuevo']);
    }
    return $user;
}