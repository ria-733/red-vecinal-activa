<?php
require 'auth.php';

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    respond(405, ['success' => false, 'message' => 'Metodo no permitido']);
}

$user = require_auth($pdo);
$in = json_input();

$uuid = trim($in['client_uuid'] ?? '');
$type = trim($in['type'] ?? '');

if (!preg_match('/^[0-9a-fA-F-]{36}$/', $uuid)) {
    respond(400, ['success' => false, 'message' => 'client_uuid no válido']);
}
if (!in_array($type, ['UTIL', 'RESUELTO'], true)) {
    respond(400, ['success' => false, 'message' => 'Tipo de validación no válido']);
}

try {
    $stmt = $pdo->prepare('SELECT id, user_id, status FROM reports WHERE client_uuid = ?');
    $stmt->execute([$uuid]);
    $report = $stmt->fetch();

    if (!$report) {
        respond(404, ['success' => false, 'message' => 'El reporte no existe en el servidor']);
    }

    // La validación es comunitaria: el autor no puede validar su propio reporte
    if ((int)$report['user_id'] === (int)$user['id']) {
        respond(403, ['success' => false, 'message' => 'No puedes validar tu propio reporte']);
    }

    // UNIQUE (report_id, user_id, type) + INSERT IGNORE: cada usuario valida una sola vez.
    // Si ya existía, rowCount() devuelve 0 y no se duplica (útil para reintentos de sincronización).
    $stmt = $pdo->prepare('INSERT IGNORE INTO validations (report_id, user_id, type) VALUES (?, ?, ?)');
    $stmt->execute([$report['id'], $user['id'], $type]);
    $already = ($stmt->rowCount() === 0);

    $stmt = $pdo->prepare(
        "SELECT COALESCE(SUM(type = 'UTIL'), 0) AS useful_count,
                COALESCE(SUM(type = 'RESUELTO'), 0) AS resolved_count
         FROM validations WHERE report_id = ?"
    );
    $stmt->execute([$report['id']]);
    $counts = $stmt->fetch();

    respond($already ? 200 : 201, [
        'success' => true,
        'message' => $already ? 'Ya habías confirmado este reporte' : 'Validación registrada',
        'report'  => [
            'id'             => (int)$report['id'],
            'client_uuid'    => $uuid,
            'status'         => $report['status'],
            'useful_count'   => (int)$counts['useful_count'],
            'resolved_count' => (int)$counts['resolved_count'],
        ],
    ]);
} catch (PDOException $e) {
    respond(500, ['success' => false, 'message' => 'Error del servidor']);
}