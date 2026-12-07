<?php
require 'auth.php';

if ($_SERVER['REQUEST_METHOD'] !== 'GET') {
    respond(405, ['success' => false, 'message' => 'Metodo no permitido']);
}

$user = require_auth($pdo);

// Filtros opcionales por URL: ?category=Bache&status=ABIERTO&lat=20.1&lng=-98.7&radius_km=2&since=2026-11-01 00:00:00
$category = trim($_GET['category'] ?? '');
$status   = trim($_GET['status'] ?? '');
$since    = trim($_GET['since'] ?? '');
$lat      = $_GET['lat'] ?? null;
$lng      = $_GET['lng'] ?? null;
$radius   = $_GET['radius_km'] ?? null;

$useDistance = is_numeric($lat) && is_numeric($lng) && is_numeric($radius);

// Los "?" se llenan en el mismo orden en que aparecen en el SQL: SELECT, WHERE, HAVING.
$selectParams = [$user['id'], $user['id']];
$sql = "SELECT r.id, r.client_uuid, r.user_id, u.name AS author, r.category, r.description,
               r.report_date, r.latitude, r.longitude, r.photo_url, r.status, r.updated_at,
               (SELECT COUNT(*) FROM validations v WHERE v.report_id = r.id AND v.type = 'UTIL') AS useful_count,
               (SELECT COUNT(*) FROM validations v WHERE v.report_id = r.id AND v.user_id = ? AND v.type = 'UTIL') AS useful_by_me,
               (SELECT COUNT(*) FROM validations v WHERE v.report_id = r.id AND v.type = 'RESUELTO') AS resolved_count,
               (SELECT COUNT(*) FROM validations v WHERE v.report_id = r.id AND v.user_id = ? AND v.type = 'RESUELTO') AS resolved_by_me";

if ($useDistance) {
    // Fórmula de Haversine: distancia en km entre dos coordenadas
    $sql .= ", 6371 * ACOS(LEAST(1, COS(RADIANS(?)) * COS(RADIANS(r.latitude))
              * COS(RADIANS(r.longitude) - RADIANS(?)) + SIN(RADIANS(?)) * SIN(RADIANS(r.latitude)))) AS distance_km";
    array_push($selectParams, $lat, $lng, $lat);
}

$sql .= " FROM reports r JOIN users u ON u.id = r.user_id WHERE 1=1";
$whereParams = [];

if ($category !== '') {
    $sql .= " AND r.category = ?";
    $whereParams[] = $category;
}
if ($status !== '') {
    $sql .= " AND r.status = ?";
    $whereParams[] = $status;
}
if ($since !== '') {
    $sql .= " AND r.updated_at > ?";
    $whereParams[] = $since;
}

$havingParams = [];
if ($useDistance) {
    $sql .= " HAVING distance_km <= ?";
    $havingParams[] = $radius;
}

$sql .= " ORDER BY r.report_date DESC LIMIT 200";

try {
    $stmt = $pdo->prepare($sql);
    $stmt->execute(array_merge($selectParams, $whereParams, $havingParams));
    $rows = $stmt->fetchAll();

    foreach ($rows as &$row) {
        $row['id']             = (int)$row['id'];
        $row['user_id']        = (int)$row['user_id'];
        $row['latitude']       = (float)$row['latitude'];
        $row['longitude']      = (float)$row['longitude'];
        $row['useful_count']   = (int)$row['useful_count'];
        $row['useful_by_me']   = ((int)$row['useful_by_me']) > 0;
        $row['resolved_count'] = (int)$row['resolved_count'];
        $row['resolved_by_me'] = ((int)$row['resolved_by_me']) > 0;
        if (isset($row['distance_km'])) {
            $row['distance_km'] = round((float)$row['distance_km'], 2);
        }
    }
    unset($row);

    respond(200, ['success' => true, 'count' => count($rows), 'reports' => $rows]);
} catch (PDOException $e) {
    respond(500, ['success' => false, 'message' => 'Error del servidor']);
}