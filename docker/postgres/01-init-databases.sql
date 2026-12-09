\set ON_ERROR_STOP on

-- Obtener credenciales desde el entorno
\getenv refuerzos_password DB_REFUERZOS_PASSWORD
\getenv espacios_password DB_ESPACIOS_PASSWORD
\getenv identidad_password DB_IDENTIDAD_PASSWORD
\getenv notificaciones_password DB_NOTIFICACIONES_PASSWORD
\getenv integracion_password DB_INTEGRACION_PASSWORD

-- Crear usuarios de aplicacion sin privilegios administrativos
CREATE ROLE refuerzos_user LOGIN PASSWORD :'refuerzos_password' NOSUPERUSER NOCREATEDB NOCREATEROLE;
CREATE ROLE espacios_user LOGIN PASSWORD :'espacios_password' NOSUPERUSER NOCREATEDB NOCREATEROLE;
CREATE ROLE identidad_user LOGIN PASSWORD :'identidad_password' NOSUPERUSER NOCREATEDB NOCREATEROLE;
CREATE ROLE notificaciones_user LOGIN PASSWORD :'notificaciones_password' NOSUPERUSER NOCREATEDB NOCREATEROLE;
CREATE ROLE integracion_user LOGIN PASSWORD :'integracion_password' NOSUPERUSER NOCREATEDB NOCREATEROLE;

-- Crear bases de datos privadas
CREATE DATABASE db_refuerzos;
CREATE DATABASE db_espacios;
CREATE DATABASE db_identidad;
CREATE DATABASE db_notificaciones;
CREATE DATABASE db_integracion;

-- Eliminar permisos generales de acceso
REVOKE ALL ON DATABASE db_refuerzos FROM PUBLIC;
REVOKE ALL ON DATABASE db_espacios FROM PUBLIC;
REVOKE ALL ON DATABASE db_identidad FROM PUBLIC;
REVOKE ALL ON DATABASE db_notificaciones FROM PUBLIC;
REVOKE ALL ON DATABASE db_integracion FROM PUBLIC;

REVOKE ALL ON DATABASE postgres FROM PUBLIC;
REVOKE ALL ON DATABASE template1 FROM PUBLIC;

-- Permitir acceso exclusivamente al servicio correspondiente
GRANT CONNECT ON DATABASE db_refuerzos TO refuerzos_user;
GRANT CONNECT ON DATABASE db_espacios TO espacios_user;
GRANT CONNECT ON DATABASE db_identidad TO identidad_user;
GRANT CONNECT ON DATABASE db_notificaciones TO notificaciones_user;
GRANT CONNECT ON DATABASE db_integracion TO integracion_user;

-- Configurar permisos internos de cada base

\connect db_refuerzos
REVOKE ALL ON SCHEMA public FROM PUBLIC;
GRANT USAGE, CREATE ON SCHEMA public TO refuerzos_user;

\connect db_espacios
REVOKE ALL ON SCHEMA public FROM PUBLIC;
GRANT USAGE, CREATE ON SCHEMA public TO espacios_user;

\connect db_identidad
REVOKE ALL ON SCHEMA public FROM PUBLIC;
GRANT USAGE, CREATE ON SCHEMA public TO identidad_user;

\connect db_notificaciones
REVOKE ALL ON SCHEMA public FROM PUBLIC;
GRANT USAGE, CREATE ON SCHEMA public TO notificaciones_user;

\connect db_integracion
REVOKE ALL ON SCHEMA public FROM PUBLIC;
GRANT USAGE, CREATE ON SCHEMA public TO integracion_user;