CREATE TABLE IF NOT EXISTS comunidade (
    id UUID PRIMARY KEY,
    nome TEXT NOT NULL,
    cau TEXT NOT NULL,
    nif TEXT NOT NULL UNIQUE,
    creada_en TIMESTAMPTZ NOT NULL,
    estado TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS instalacion (
    id UUID PRIMARY KEY,
    comunidade_id UUID NOT NULL REFERENCES comunidade (id),
    nome TEXT NOT NULL,
    tecnoloxia TEXT NOT NULL,
    potencia_instalada_w BIGINT NOT NULL,
    cups_xeracion TEXT NOT NULL UNIQUE,
    latitude_micro INTEGER NOT NULL,
    lonxitude_micro INTEGER NOT NULL,
    referencia_catastral TEXT,
    centro_transformacion TEXT,
    posta_en_servizo_en DATE,
    estado TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS inversor (
    id UUID PRIMARY KEY,
    instalacion_id UUID NOT NULL REFERENCES instalacion (id) ON DELETE CASCADE,
    potencia_maxima_w BIGINT NOT NULL,
    modelo TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS punto_subministro (
    id UUID PRIMARY KEY,
    comunidade_id UUID NOT NULL REFERENCES comunidade (id),
    cups TEXT NOT NULL UNIQUE,
    latitude_micro INTEGER NOT NULL,
    lonxitude_micro INTEGER NOT NULL,
    referencia_catastral TEXT,
    centro_transformacion TEXT,
    comercializadora TEXT,
    estado TEXT NOT NULL,
    motivo_estado TEXT,
    codigo_hash TEXT UNIQUE,
    codigo_prefixo TEXT
);

CREATE TABLE IF NOT EXISTS validacion_proximidade (
    id UUID PRIMARY KEY,
    punto_id UUID NOT NULL REFERENCES punto_subministro (id),
    instalacion_id UUID NOT NULL REFERENCES instalacion (id),
    version_norma TEXT NOT NULL,
    veredicto TEXT NOT NULL,
    via_aplicada TEXT,
    distancia_metros INTEGER,
    hash_entrada TEXT NOT NULL,
    instante TIMESTAMPTZ NOT NULL,
    caducidade TIMESTAMPTZ NOT NULL
);

CREATE TABLE IF NOT EXISTS via_comprobada (
    validacion_id UUID NOT NULL REFERENCES validacion_proximidade (id) ON DELETE CASCADE,
    orde INTEGER NOT NULL,
    criterio TEXT NOT NULL,
    resultado TEXT NOT NULL,
    detalle TEXT NOT NULL,
    PRIMARY KEY (validacion_id, orde)
);

CREATE TABLE IF NOT EXISTS evidencia (
    validacion_id UUID NOT NULL REFERENCES validacion_proximidade (id) ON DELETE CASCADE,
    orde INTEGER NOT NULL,
    tipo TEXT NOT NULL,
    referencia TEXT NOT NULL,
    instante TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (validacion_id, orde)
);

CREATE TABLE IF NOT EXISTS acordo_reparto (
    id UUID PRIMARY KEY,
    comunidade_id UUID NOT NULL REFERENCES comunidade (id),
    estado TEXT NOT NULL,
    data_recepcion TIMESTAMPTZ,
    data_activacion TIMESTAMPTZ,
    revogado_en TIMESTAMPTZ
);

CREATE TABLE IF NOT EXISTS adhesion (
    acordo_id UUID NOT NULL REFERENCES acordo_reparto (id) ON DELETE CASCADE,
    punto_id UUID NOT NULL REFERENCES punto_subministro (id),
    asinada_en TIMESTAMPTZ NOT NULL,
    evidencia TEXT NOT NULL,
    retirada_en TIMESTAMPTZ,
    motivo_retirada TEXT,
    PRIMARY KEY (acordo_id, punto_id)
);

CREATE TABLE IF NOT EXISTS version_coeficientes (
    id UUID PRIMARY KEY,
    acordo_id UUID NOT NULL REFERENCES acordo_reparto (id),
    comunidade_id UUID NOT NULL REFERENCES comunidade (id),
    numero INTEGER NOT NULL,
    tipo TEXT NOT NULL,
    ano INTEGER NOT NULL,
    vixencia_dende TIMESTAMPTZ NOT NULL,
    vixencia_ata TIMESTAMPTZ,
    importacion_id UUID,
    UNIQUE (acordo_id, numero)
);

CREATE TABLE IF NOT EXISTS coeficiente_constante (
    version_id UUID NOT NULL REFERENCES version_coeficientes (id) ON DELETE CASCADE,
    punto_id UUID NOT NULL REFERENCES punto_subministro (id),
    beta INTEGER NOT NULL,
    PRIMARY KEY (version_id, punto_id)
);

CREATE TABLE IF NOT EXISTS coeficiente_mes (
    version_id UUID NOT NULL REFERENCES version_coeficientes (id) ON DELETE CASCADE,
    punto_id UUID NOT NULL REFERENCES punto_subministro (id),
    mes INTEGER NOT NULL,
    betas TEXT NOT NULL,
    PRIMARY KEY (version_id, punto_id, mes)
);

CREATE TABLE IF NOT EXISTS serie_lectura (
    id UUID PRIMARY KEY,
    suxeito_tipo TEXT NOT NULL,
    suxeito_id UUID NOT NULL,
    ano INTEGER NOT NULL,
    mes INTEGER NOT NULL,
    tipo TEXT NOT NULL,
    valores TEXT NOT NULL,
    importacion_id UUID,
    UNIQUE (suxeito_tipo, suxeito_id, ano, mes, tipo)
);

CREATE TABLE IF NOT EXISTS importacion (
    id UUID PRIMARY KEY,
    fonte TEXT NOT NULL,
    orixe TEXT NOT NULL,
    parametros TEXT NOT NULL,
    hash TEXT NOT NULL UNIQUE,
    descargado_en TIMESTAMPTZ NOT NULL,
    licenza TEXT NOT NULL,
    version_dato TEXT NOT NULL,
    estado TEXT NOT NULL,
    filas INTEGER NOT NULL,
    erros TEXT
);

CREATE TABLE IF NOT EXISTS reparto (
    id UUID PRIMARY KEY,
    comunidade_id UUID NOT NULL REFERENCES comunidade (id),
    periodo TEXT NOT NULL,
    estado TEXT NOT NULL,
    version_coeficientes_id UUID NOT NULL REFERENCES version_coeficientes (id),
    hash_entrada TEXT NOT NULL,
    solicitado_en TIMESTAMPTZ NOT NULL,
    calculado_por TEXT,
    id_remoto TEXT,
    hash_resultado TEXT,
    erro TEXT
);

CREATE TABLE IF NOT EXISTS resultado_socia (
    reparto_id UUID NOT NULL REFERENCES reparto (id) ON DELETE CASCADE,
    punto_id UUID NOT NULL REFERENCES punto_subministro (id),
    autoconsumo TEXT NOT NULL,
    excedente TEXT NOT NULL,
    PRIMARY KEY (reparto_id, punto_id)
);

CREATE TABLE IF NOT EXISTS liquidacion (
    id UUID PRIMARY KEY,
    comunidade_id UUID NOT NULL REFERENCES comunidade (id),
    periodo TEXT NOT NULL,
    tipo TEXT NOT NULL,
    estado TEXT NOT NULL,
    reparto_id UUID NOT NULL REFERENCES reparto (id),
    prezo_enerxia_centimos_kwh INTEGER NOT NULL,
    prezo_excedente_centimos_kwh INTEGER NOT NULL,
    consumo_wh BIGINT NOT NULL,
    autoconsumo_wh BIGINT NOT NULL,
    excedente_wh BIGINT NOT NULL,
    importe_centimos BIGINT NOT NULL,
    pechada_en TIMESTAMPTZ
);

CREATE TABLE IF NOT EXISTS linia_liquidacion (
    liquidacion_id UUID NOT NULL REFERENCES liquidacion (id) ON DELETE CASCADE,
    punto_id UUID NOT NULL REFERENCES punto_subministro (id),
    consumo_wh BIGINT NOT NULL,
    autoconsumo_wh BIGINT NOT NULL,
    excedente_wh BIGINT NOT NULL,
    importe_centimos BIGINT NOT NULL,
    PRIMARY KEY (liquidacion_id, punto_id)
);

CREATE TABLE IF NOT EXISTS asento_compensatorio (
    id UUID PRIMARY KEY,
    liquidacion_id UUID NOT NULL REFERENCES liquidacion (id) ON DELETE CASCADE,
    liquidacion_rectificada_id UUID NOT NULL REFERENCES liquidacion (id),
    punto_id UUID NOT NULL REFERENCES punto_subministro (id),
    delta_wh BIGINT NOT NULL,
    delta_centimos BIGINT NOT NULL,
    motivo TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS idempotencia (
    clave TEXT NOT NULL,
    suxeito TEXT NOT NULL,
    ruta TEXT NOT NULL,
    hash_corpo TEXT NOT NULL,
    resposta_status INTEGER NOT NULL,
    resposta_corpo TEXT NOT NULL,
    content_type TEXT,
    location TEXT,
    creada_en TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (clave, suxeito, ruta)
);

CREATE TABLE IF NOT EXISTS notificacion (
    id UUID PRIMARY KEY,
    comunidade_id UUID NOT NULL REFERENCES comunidade (id),
    tipo TEXT NOT NULL,
    detalle TEXT NOT NULL,
    creada_en TIMESTAMPTZ NOT NULL,
    leida BOOLEAN NOT NULL
);



CREATE INDEX IF NOT EXISTS ponto_comunidade ON punto_subministro (comunidade_id);
CREATE INDEX IF NOT EXISTS serie_suxeito ON serie_lectura (suxeito_tipo, suxeito_id, ano, mes, tipo);
CREATE INDEX IF NOT EXISTS liquidacion_periodo ON liquidacion (comunidade_id, periodo);
CREATE INDEX IF NOT EXISTS validacion_punto ON validacion_proximidade (punto_id, instante DESC);

CREATE TABLE IF NOT EXISTS edificio_catastro (
    bbox TEXT PRIMARY KEY,
    rc TEXT NOT NULL,
    anel TEXT NOT NULL,
    consultado_en TIMESTAMPTZ NOT NULL,
    fonte TEXT NOT NULL
);
CREATE INDEX IF NOT EXISTS edificio_catastro_rc ON edificio_catastro (rc);

CREATE TABLE IF NOT EXISTS edificio_fondo (
    bbox TEXT NOT NULL,
    rc TEXT NOT NULL,
    anel TEXT NOT NULL,
    consultado_en TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (bbox, rc)
);

CREATE TABLE IF NOT EXISTS consentimento (
    punto_id UUID NOT NULL REFERENCES punto_subministro (id),
    comunidade_id UUID NOT NULL REFERENCES comunidade (id),
    publico BOOLEAN NOT NULL,
    actualizado_en TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (punto_id, comunidade_id)
);

CREATE TABLE IF NOT EXISTS comunidade_codigo (
    id UUID PRIMARY KEY,
    comunidade_id UUID NOT NULL REFERENCES comunidade (id),
    tipo TEXT NOT NULL,
    hash TEXT NOT NULL UNIQUE,
    prefixo TEXT NOT NULL,
    creado_en TIMESTAMPTZ NOT NULL,
    revogado_en TIMESTAMPTZ,
    UNIQUE (comunidade_id, tipo)
);

CREATE TABLE IF NOT EXISTS token_acceso (
    hash TEXT PRIMARY KEY,
    comunidade_id UUID NOT NULL REFERENCES comunidade (id),
    punto_id UUID REFERENCES punto_subministro (id),
    capacidade TEXT NOT NULL,
    creado_en TIMESTAMPTZ NOT NULL,
    caduca_en TIMESTAMPTZ NOT NULL
);

CREATE TABLE IF NOT EXISTS actividade (
    id UUID PRIMARY KEY,
    comunidade_id UUID NOT NULL REFERENCES comunidade (id),
    tipo TEXT NOT NULL,
    detalle TEXT NOT NULL,
    instante TIMESTAMPTZ NOT NULL
);

CREATE INDEX IF NOT EXISTS ponto_comunidade ON punto_subministro (comunidade_id);
CREATE INDEX IF NOT EXISTS serie_suxeito ON serie_lectura (suxeito_tipo, suxeito_id, ano, mes, tipo);
CREATE INDEX IF NOT EXISTS liquidacion_periodo ON liquidacion (comunidade_id, periodo);
CREATE INDEX IF NOT EXISTS validacion_punto ON validacion_proximidade (punto_id, instante DESC);

CREATE TABLE IF NOT EXISTS edificio_catastro (
    bbox TEXT PRIMARY KEY,
    rc TEXT NOT NULL,
    anel TEXT NOT NULL,
    consultado_en TIMESTAMPTZ NOT NULL,
    fonte TEXT NOT NULL
);
CREATE INDEX IF NOT EXISTS edificio_catastro_rc ON edificio_catastro (rc);


