CREATE TABLE IF NOT EXISTS boletas_compra (
    ticket_id BIGINT NOT NULL PRIMARY KEY,
    evento_id BIGINT NOT NULL,
    evento_nombre VARCHAR(200) NOT NULL,
    evento_fecha DATE,
    usuario_id VARCHAR(255) NOT NULL,
    titular VARCHAR(255) NOT NULL,
    total DECIMAL(12, 2) NOT NULL,
    estado VARCHAR(30) NOT NULL,
    fecha_emision TIMESTAMP(6) NOT NULL
);
