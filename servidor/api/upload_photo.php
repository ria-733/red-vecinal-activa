<?php
require 'auth.php';

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    respond(405, ['success' => false, 'message' => 'Metodo no permitido']);
}

$user = require_auth($pdo);

// Esta petición no es JSON: llega como multipart/form-data (campo "client_uuid" + archivo "photo")
$uuid = trim($_POST['client_uuid'] ?? '');
if (!preg_match('/^[0-9a-fA-F-]{36}$/', $uuid)) {
    respond(400, ['success' => false, 'message' => 'client_uuid no válido']);
}

if (!isset($_FILES['photo']) || $_FILES['photo']['error'] !== UPLOAD_ERR_OK) {
    $codigo = $_FILES['photo']['error'] ?? 'sin archivo';
    respond(400, ['success' => false, 'message' => 'No se recibió la foto (código ' . $codigo . ')']);
}

$tmp = $_FILES['photo']['tmp_name'];

// Límite de tamaño: 3 MB (la app ya la reduce a ~300 KB)
if ($_FILES['photo']['size'] > 3 * 1024 * 1024) {
    respond(400, ['success' => false, 'message' => 'La foto pesa más de 3 MB']);
}

// Se revisa el contenido real del archivo, no solo su extensión
$info = @getimagesize($tmp);
if ($info === false || $info['mime'] !== 'image/jpeg') {
    respond(400, ['success' => false, 'message' => 'Solo se aceptan imágenes JPEG']);
}

try {
    $stmt = $pdo->prepare('SELECT id, user_id, status FROM reports WHERE client_uuid = ?');
    $stmt->execute([$uuid]);
    $report = $stmt->fetch();

    if (!$report) {
        respond(404, ['success' => false, 'message' => 'El reporte no existe en el servidor']);
    }
    if ((int)$report['user_id'] !== (int)$user['id']) {
        respond(403, ['success' => false, 'message' => 'Solo el autor puede agregar la foto']);
    }

    $dir = __DIR__ . '/uploads';
    if (!is_dir($dir)) {
        mkdir($dir, 0775, true);
    }

    // El nombre del archivo es el UUID del reporte (ya validado arriba): no se usa el nombre que mande el cliente
    $destino = $dir . '/' . $uuid . '.jpg';
    if (!move_uploaded_file($tmp, $destino)) {
        respond(500, ['success' => false, 'message' => 'No se pudo guardar la foto en el servidor']);
    }

    $relativa = 'uploads/' . $uuid . '.jpg';
    $pdo->prepare('UPDATE reports SET photo_url = ? WHERE id = ?')->execute([$relativa, $report['id']]);

    respond(200, [
        'success' => true,
        'message' => 'Foto guardada',
        'report'  => [
            'id'          => (int)$report['id'],
            'client_uuid' => $uuid,
            'status'      => $report['status'],
            'photo_url'   => $relativa,
        ],
    ]);
} catch (PDOException $e) {
    respond(500, ['success' => false, 'message' => 'Error del servidor']);
}