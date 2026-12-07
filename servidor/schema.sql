-- phpMyAdmin SQL Dump
-- version 5.2.1
-- https://www.phpmyadmin.net/
--
-- Servidor: 127.0.0.1
-- Tiempo de generación: 04-12-2026 a las 17:32:27
-- Versión del servidor: 10.4.32-MariaDB
-- Versión de PHP: 8.2.12

SET SQL_MODE = "NO_AUTO_VALUE_ON_ZERO";
START TRANSACTION;
SET time_zone = "+00:00";


/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!40101 SET NAMES utf8mb4 */;

--
-- Base de datos: `red_vecinal`
--

-- --------------------------------------------------------

--
-- Estructura de tabla para la tabla `reports`
--

CREATE TABLE `reports` (
  `id` int(11) NOT NULL,
  `client_uuid` varchar(36) NOT NULL,
  `user_id` int(11) NOT NULL,
  `category` varchar(50) NOT NULL,
  `description` text NOT NULL,
  `report_date` datetime NOT NULL,
  `latitude` decimal(10,7) NOT NULL,
  `longitude` decimal(10,7) NOT NULL,
  `photo_url` varchar(255) DEFAULT NULL,
  `status` enum('ABIERTO','EN_PROCESO','RESUELTO') NOT NULL DEFAULT 'ABIERTO',
  `updated_at` datetime NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp()
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Volcado de datos para la tabla `reports`
--

INSERT INTO `reports` (`id`, `client_uuid`, `user_id`, `category`, `description`, `report_date`, `latitude`, `longitude`, `photo_url`, `status`, `updated_at`) VALUES
(1, '550e8400-e29b-41d4-a716-446655440000', 2, 'Bache', 'Bache grande frente a la escuela', '2026-11-26 18:30:00', 20.1011000, -98.7591000, NULL, 'ABIERTO', '2026-11-26 20:08:47'),
(2, 'bfbe5c07-fbae-4574-8690-d4279c0ce0e1', 2, 'Bache', 'Recolector dé basura pasará a las 11:00 am', '2026-11-26 23:37:36', 20.0267367, -98.3242950, NULL, 'ABIERTO', '2026-11-28 22:31:16'),
(3, '58f97b3c-f7fc-4d61-b4bb-e73e9084bec3', 2, 'Bache', 'Recolector dé basura pasará a las 11', '2026-11-26 23:38:28', 20.0267300, -98.3243367, NULL, 'RESUELTO', '2026-12-03 00:10:04'),
(4, '47d04f3d-af1f-436a-a29f-e3c81138a87e', 2, 'Basura acumulada', 'Mucho basura', '2026-11-26 23:39:55', 20.0267600, -98.3243017, NULL, 'ABIERTO', '2026-11-28 22:31:17'),
(5, 'ab012cf5-4a16-4ee1-b164-0ade3f172ec1', 2, 'Basura acumulada', 'Ay demasiada basura acumulada en la la esquina de la calle corregidora', '2026-11-28 22:23:30', 20.0267600, -98.3242717, NULL, 'RESUELTO', '2026-12-03 23:45:36'),
(6, '034f66c5-17b2-4f5d-a764-4104c702f926', 2, 'Riesgo en vía pública', 'Existe riesgo debido a que la iluminación en calle doria es muy mala', '2026-11-28 22:24:55', 20.0266433, -98.3243150, NULL, 'ABIERTO', '2026-11-28 22:31:17'),
(7, 'e7cdf2dc-b64e-48e2-a092-e95937e1b97d', 2, 'Riesgo en vía pública', 'Hay demasiados baches en la calle corregidora sé pide manejar con precaución', '2026-11-28 22:28:36', 20.0267300, -98.3243033, NULL, 'ABIERTO', '2026-11-28 22:31:17'),
(8, 'caacbffc-b4e7-457e-bd73-4d9b82e44161', 2, 'Luminaria apagada', 'El callé corregidora la iluminación es tenue favor de tomar precauciones', '2026-11-28 22:43:27', 20.0267333, -98.3242967, NULL, 'ABIERTO', '2026-11-28 22:43:30'),
(9, '57e443e2-7d12-4e5f-9f8e-765f7e62958b', 2, 'Basura acumulada', 'En esquina con calle corregidora hay mucha basura acumulada', '2026-11-28 22:44:37', 20.0266617, -98.3243917, NULL, 'RESUELTO', '2026-11-30 22:12:46'),
(10, 'ac844207-a7c1-4839-8162-5f898dbbf228', 4, 'Accesibilidad', 'Ay riesgo de acceso por la vía', '2026-11-30 22:19:27', 20.0267300, -98.3242800, NULL, 'EN_PROCESO', '2026-12-02 20:28:43'),
(11, '11111111-2222-3333-4444-555555555555', 5, 'Bache', 'Bache grande frente a la escuela', '2026-11-29 10:00:00', 20.0267000, -98.3243000, NULL, 'RESUELTO', '2026-12-02 19:23:44'),
(12, '22222222-3333-4444-5555-666666666666', 5, 'Bache', 'Reporte lejano de prueba en CDMX', '2026-12-02 23:00:00', 19.4326000, -99.1332000, NULL, 'ABIERTO', '2026-12-02 23:42:57'),
(13, '0bb64b87-dd6d-4c64-b862-74227f9b4ab3', 2, 'Bache', 'Bache en calle diamante favor de tener precauciones para manejar', '2026-12-03 22:05:57', 20.0434250, -98.3764350, 'uploads/0bb64b87-dd6d-4c64-b862-74227f9b4ab3.jpg', 'ABIERTO', '2026-12-03 22:29:11'),
(14, 'cb32d3f7-8730-4299-b8b5-2f819321d0a3', 2, 'Luminaria apagada', 'En calle obsidiana la iluminación es inestable tener precauciones al caminar por ahí', '2026-12-03 22:17:16', 20.0434550, -98.3763967, 'uploads/cb32d3f7-8730-4299-b8b5-2f819321d0a3.jpg', 'RESUELTO', '2026-12-03 23:46:01'),
(15, '014b14e3-fe52-4b6e-a3c2-44ab4fc7a906', 2, 'Riesgo en vía pública', 'Ay riesgo en vía pública dé calle diamante debido a escombros', '2026-12-04 09:10:31', 20.0434850, -98.3763150, 'uploads/014b14e3-fe52-4b6e-a3c2-44ab4fc7a906.jpg', 'ABIERTO', '2026-12-04 09:44:22'),
(16, 'a6e1bb11-677a-4836-bd8f-59249ed502b8', 2, 'Basura acumulada', 'Basura acumulada en la esquina dé callé diamante', '2026-12-04 09:46:46', 20.0434583, -98.3764167, 'uploads/a6e1bb11-677a-4836-bd8f-59249ed502b8.jpg', 'ABIERTO', '2026-12-04 09:47:24');

-- --------------------------------------------------------

--
-- Estructura de tabla para la tabla `sessions`
--

CREATE TABLE `sessions` (
  `id` int(11) NOT NULL,
  `user_id` int(11) NOT NULL,
  `token_hash` char(64) NOT NULL,
  `created_at` datetime NOT NULL DEFAULT current_timestamp()
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Volcado de datos para la tabla `sessions`
--

INSERT INTO `sessions` (`id`, `user_id`, `token_hash`, `created_at`) VALUES
(1, 2, 'faaa3bc3a9f5b52eab527cea567adcd12bbbfa8ec2703e278b08fd38b815ff3d', '2026-12-03 23:45:08'),
(2, 2, '0e01139929a48d3a2b00aec09ac4f6da52c3e0c82ad129d30a12024affd22b7c', '2026-12-04 00:14:30');

-- --------------------------------------------------------

--
-- Estructura de tabla para la tabla `users`
--

CREATE TABLE `users` (
  `id` int(11) NOT NULL,
  `name` varchar(100) NOT NULL,
  `email` varchar(150) NOT NULL,
  `password_hash` varchar(255) NOT NULL,
  `role` enum('USER','ADMIN') NOT NULL DEFAULT 'USER',
  `token` varchar(64) DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT current_timestamp()
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Volcado de datos para la tabla `users`
--

INSERT INTO `users` (`id`, `name`, `email`, `password_hash`, `role`, `token`, `created_at`) VALUES
(2, 'Montserrat', 'm0612365@gmail.com', '$2y$10$rOIQdYHkdU239D.7CNOUquBRFtZy8bC8vZAzShxdLdUEdMnOapgxG', 'ADMIN', NULL, '2026-11-26 19:52:46'),
(3, 'Carlos', 'carlos.prueba@gmail.com', '$2y$10$NIZ2LfQBcPehGzarU7H25.mutx8dKC17GF2uTX.O3V39Q08.aAoba', 'USER', NULL, '2026-11-26 23:12:40'),
(4, 'Rubí', '2430766@upt.edu.mx', '$2y$10$0c2jC9223he8J59TkfWNGOA48MfbfKk/3ZWMJj.zfISPy4eFMGePC', 'USER', NULL, '2026-11-30 22:16:08'),
(5, 'Prueba A', 'pruebaa@correo.com', '$2y$10$lIq8NoHQhy2DEMKALwST/OhkmHNcZkXznbvlsXBglMM3/bFTa9tji', 'USER', NULL, '2026-12-01 14:35:44'),
(6, 'Prueba B', 'pruebab@correo.com', '$2y$10$4crHln6M5Co6UFxKKPz7DeJD4hCSRKWUjCf/hWcWVzCpJHZBOC386', 'ADMIN', NULL, '2026-12-01 14:44:56');

-- --------------------------------------------------------

--
-- Estructura de tabla para la tabla `validations`
--

CREATE TABLE `validations` (
  `id` int(11) NOT NULL,
  `report_id` int(11) NOT NULL,
  `user_id` int(11) NOT NULL,
  `type` enum('UTIL','RESUELTO') NOT NULL,
  `created_at` datetime NOT NULL DEFAULT current_timestamp()
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Volcado de datos para la tabla `validations`
--

INSERT INTO `validations` (`id`, `report_id`, `user_id`, `type`, `created_at`) VALUES
(1, 11, 6, 'UTIL', '2026-12-01 15:04:57'),
(3, 11, 6, 'RESUELTO', '2026-12-01 15:14:35'),
(4, 8, 4, 'UTIL', '2026-12-02 20:23:34'),
(5, 8, 4, 'RESUELTO', '2026-12-02 20:23:34'),
(6, 4, 4, 'UTIL', '2026-12-02 20:23:34'),
(7, 4, 4, 'RESUELTO', '2026-12-02 20:23:34'),
(8, 3, 4, 'UTIL', '2026-12-02 20:28:00'),
(9, 3, 4, 'RESUELTO', '2026-12-02 20:28:03');

--
-- Índices para tablas volcadas
--

--
-- Indices de la tabla `reports`
--
ALTER TABLE `reports`
  ADD PRIMARY KEY (`id`),
  ADD UNIQUE KEY `client_uuid` (`client_uuid`),
  ADD KEY `user_id` (`user_id`);

--
-- Indices de la tabla `sessions`
--
ALTER TABLE `sessions`
  ADD PRIMARY KEY (`id`),
  ADD UNIQUE KEY `token_hash` (`token_hash`),
  ADD KEY `user_id` (`user_id`);

--
-- Indices de la tabla `users`
--
ALTER TABLE `users`
  ADD PRIMARY KEY (`id`),
  ADD UNIQUE KEY `email` (`email`);

--
-- Indices de la tabla `validations`
--
ALTER TABLE `validations`
  ADD PRIMARY KEY (`id`),
  ADD UNIQUE KEY `uq_validation` (`report_id`,`user_id`,`type`),
  ADD KEY `user_id` (`user_id`);

--
-- AUTO_INCREMENT de las tablas volcadas
--

--
-- AUTO_INCREMENT de la tabla `reports`
--
ALTER TABLE `reports`
  MODIFY `id` int(11) NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=17;

--
-- AUTO_INCREMENT de la tabla `sessions`
--
ALTER TABLE `sessions`
  MODIFY `id` int(11) NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=3;

--
-- AUTO_INCREMENT de la tabla `users`
--
ALTER TABLE `users`
  MODIFY `id` int(11) NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=7;

--
-- AUTO_INCREMENT de la tabla `validations`
--
ALTER TABLE `validations`
  MODIFY `id` int(11) NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=10;

--
-- Restricciones para tablas volcadas
--

--
-- Filtros para la tabla `reports`
--
ALTER TABLE `reports`
  ADD CONSTRAINT `reports_ibfk_1` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE;

--
-- Filtros para la tabla `sessions`
--
ALTER TABLE `sessions`
  ADD CONSTRAINT `sessions_ibfk_1` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE;

--
-- Filtros para la tabla `validations`
--
ALTER TABLE `validations`
  ADD CONSTRAINT `validations_ibfk_1` FOREIGN KEY (`report_id`) REFERENCES `reports` (`id`) ON DELETE CASCADE,
  ADD CONSTRAINT `validations_ibfk_2` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE;
COMMIT;

/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
