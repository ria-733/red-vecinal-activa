<?php
// Configuracion comun: conexion a MySQL y funciones de ayuda.
header('Content-Type: application/json; charset=utf-8');

// Responde en JSON con un codigo HTTP y termina el script.
function respond($code, $data) {
    http_response_code($code);
    echo json_encode($data, JSON_UNESCAPED_UNICODE);
    exit;
}

// Lee el cuerpo JSON que manda la app (o Postman en modo raw/JSON).
function json_input() {
    $raw = file_get_contents('php://input');
    $data = json_decode($raw, true);
    return is_array($data) ? $data : [];
}

$DB_HOST = 'localhost';
$DB_NAME = 'red_vecinal';
$DB_USER = 'root';   // usuario por defecto de XAMPP
$DB_PASS = '';       // sin contrasena por defecto en XAMPP

try {
    $pdo = new PDO(
        "mysql:host=$DB_HOST;dbname=$DB_NAME;charset=utf8mb4",
        $DB_USER,
        $DB_PASS,
        [
            PDO::ATTR_ERRMODE            => PDO::ERRMODE_EXCEPTION,
            PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
        ]
    );
} catch (PDOException $e) {
    respond(500, ['success' => false, 'message' => 'No se pudo conectar a la base de datos']);
}