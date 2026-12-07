<?php
require 'auth.php';

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    respond(405, ['success' => false, 'message' => 'Metodo no permitido']);
}

$user = require_auth($pdo);
$in = json_input();

// Debe coincidir con la lista CATEGORIAS de MainActivity (sin "Todas")
$CATEGORIAS = ['Bache', 'Luminaria apagada', 'Basura acumulada', 'Riesgo en vía pública', 'Accesibilidad'];

$uuid        = trim($in['client_uuid'] ?? '');
$category    = trim($in['category'] ?? '');
$description = trim($in['description'] ?? '');
$reportDate  = trim($in['report_date'] ?? '');
$latitude    = $in['latitude'] ?? null;
$longitude   = $in['longitude'] ?? null;

// ---- Validaciones ----
if (!preg_match('/^[0-9a-fA-F-]{36}$/', $uuid)) {
    respond(400, ['success' => false, 'message' => 'client_uuid no válido']);
}
if (!in_array($category, $CATEGORIAS, true)) {
    respond(400, ['success' => false, 'message' => 'Categoría no válida']);
}
if ($description === '' || mb_strlen($description) > 500) {
    respond(400, ['success' => false, 'message' => 'La descripción es obligatoria (máximo 500 caracteres)']);
}
$d = DateTime::createFromFormat('Y-m-d H:i:s', $reportDate);
if (!$d || $d->format('Y-m-d H:i:s') !== $reportDate) {
    respond(400, ['success' => false, 'message' => 'Fecha no válida (usa yyyy-MM-dd HH:mm:ss)']);
}
if (!is_numeric($latitude) || !is_numeric($longitude)
    || $latitude < -90 || $latitude > 90 || $longitude < -180 || $longitude > 180) {
    respond(400, ['success' => false, 'message' => 'Ubicación no válida']);
}

try {
    // Si ese client_uuid ya existe, es un reintento de sincronización: NO se duplica.
    $stmt = $pdo->prepare('SELECT id, user_id, status FROM reports WHERE client_uuid = ?');
    $stmt->execute([$uuid]);
    $existing = $stmt->fetch();

    if ($existing) {
        if ((int)$existing['user_id'] !== (int)$user['id']) {
            respond(409, ['success' => false, 'message' => 'Ese identificador pertenece a otro usuario']);
        }
        respond(200, [
            'success' => true,
            'message' => 'El reporte ya estaba registrado',
            'report'  => ['id' => (int)$existing['id'], 'client_uuid' => $uuid, 'status' => $existing['status']],
        ]);
    }

    $stmt = $pdo->prepare(
        'INSERT INTO reports (client_uuid, user_id, category, description, report_date, latitude, longitude)
         VALUES (?, ?, ?, ?, ?, ?, ?)'
    );
    $stmt->execute([$uuid, $user['id'], $category, $description, $reportDate, $latitude, $longitude]);

    respond(201, [
        'success' => true,
        'message' => 'Reporte creado',
        'report'  => ['id' => (int)$pdo->lastInsertId(), 'client_uuid' => $uuid, 'status' => 'ABIERTO'],
    ]);
} catch (PDOException $e) {
    respond(500, ['success' => false, 'message' => 'Error del servidor']);
}