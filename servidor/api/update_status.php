<?php
require 'auth.php';

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    respond(405, ['success' => false, 'message' => 'Metodo no permitido']);
}

$user = require_auth($pdo);
$in = json_input();

$uuid   = trim($in['client_uuid'] ?? '');
$status = trim($in['status'] ?? '');

if (!preg_match('/^[0-9a-fA-F-]{36}$/', $uuid)) {
    respond(400, ['success' => false, 'message' => 'client_uuid no válido']);
}
if (!in_array($status, ['ABIERTO', 'EN_PROCESO', 'RESUELTO'], true)) {
    respond(400, ['success' => false, 'message' => 'Estado no válido']);
}

try {
    $stmt = $pdo->prepare('SELECT id, user_id FROM reports WHERE client_uuid = ?');
    $stmt->execute([$uuid]);
    $report = $stmt->fetch();

    if (!$report) {
        respond(404, ['success' => false, 'message' => 'El reporte no existe en el servidor']);
    }

    // Solo el autor o un administrador pueden cambiar el estado
    $esAutor = ((int)$report['user_id'] === (int)$user['id']);
    $esAdmin = ($user['role'] === 'ADMIN');
    if (!$esAutor && !$esAdmin) {
        respond(403, ['success' => false, 'message' => 'Solo el autor o un administrador puede cambiar el estado']);
    }

    $pdo->prepare('UPDATE reports SET status = ? WHERE id = ?')->execute([$status, $report['id']]);

    respond(200, [
        'success' => true,
        'message' => 'Estado actualizado',
        'report'  => ['id' => (int)$report['id'], 'client_uuid' => $uuid, 'status' => $status],
    ]);
} catch (PDOException $e) {
    respond(500, ['success' => false, 'message' => 'Error del servidor']);
}