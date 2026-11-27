ALTER TABLE ordenes_fotos ADD COLUMN contenido BYTEA;
ALTER TABLE ordenes_fotos ADD COLUMN tipo_contenido VARCHAR(30);
ALTER TABLE ordenes_fotos ADD CONSTRAINT evidencia_binaria_valida CHECK (
    (contenido IS NULL AND tipo_contenido IS NULL) OR
    (contenido IS NOT NULL AND tipo_contenido IN ('image/jpeg', 'image/png') AND OCTET_LENGTH(contenido) BETWEEN 1 AND 3145728)
);
