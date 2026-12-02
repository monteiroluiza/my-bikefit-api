-- Necessario para a exclusion constraint que impede horarios sobrepostos
CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TABLE users (
    id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name          varchar(120) NOT NULL,
    email         varchar(255) NOT NULL,
    phone         varchar(30)  NOT NULL,
    role          varchar(20)  NOT NULL CHECK (role IN ('CLIENT', 'PROVIDER')),
    password_hash varchar(100) NOT NULL,
    token_version integer      NOT NULL DEFAULT 0,
    active        boolean      NOT NULL DEFAULT true,
    created_at    timestamptz  NOT NULL DEFAULT now(),
    updated_at    timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT uq_users_email UNIQUE (email)
);

CREATE TABLE services (
    id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name             varchar(120) NOT NULL,
    description      text,
    duration_minutes integer      NOT NULL CHECK (duration_minutes > 0),
    price_cents      integer      NOT NULL CHECK (price_cents > 0),
    currency         char(3)      NOT NULL DEFAULT 'BRL',
    active           boolean      NOT NULL DEFAULT true,
    created_at       timestamptz  NOT NULL DEFAULT now(),
    updated_at       timestamptz  NOT NULL DEFAULT now()
);

CREATE TABLE availability_slots (
    id                 uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    provider_id        uuid        NOT NULL REFERENCES users (id),
    service_id         uuid        NOT NULL REFERENCES services (id),
    starts_at          timestamptz NOT NULL,
    ends_at            timestamptz NOT NULL,
    publication_status varchar(20) NOT NULL CHECK (publication_status IN ('published', 'unpublished')),
    created_at         timestamptz NOT NULL DEFAULT now(),
    updated_at         timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ck_slot_interval CHECK (ends_at > starts_at),
    -- Unico erro do calendario: horario publicado sobreposto a outro do mesmo prestador
    CONSTRAINT ex_slot_no_overlap EXCLUDE USING gist (
        provider_id WITH =,
        tstzrange(starts_at, ends_at, '[)') WITH &&
    ) WHERE (publication_status = 'published')
);
CREATE INDEX ix_slots_starts_at ON availability_slots (starts_at);

CREATE TABLE appointments (
    id                        uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    client_id                 uuid         NOT NULL REFERENCES users (id),
    provider_id               uuid         NOT NULL REFERENCES users (id),
    slot_id                   uuid         NOT NULL REFERENCES availability_slots (id),
    service_id                uuid         NOT NULL REFERENCES services (id),
    status                    varchar(20)  NOT NULL CHECK (status IN
        ('pending', 'confirmed', 'completed', 'rejected', 'cancelled', 'no_show', 'expired')),
    starts_at                 timestamptz  NOT NULL,
    ends_at                   timestamptz  NOT NULL,
    service_name_snapshot     varchar(120) NOT NULL,
    price_cents_snapshot      integer      NOT NULL,
    duration_minutes_snapshot integer      NOT NULL,
    currency                  char(3)      NOT NULL,
    client_notes              text,
    internal_notes            text,
    idempotency_key           varchar(100),
    confirmed_at              timestamptz,
    completed_at              timestamptz,
    cancelled_at              timestamptz,
    cancelled_by              varchar(20) CHECK (cancelled_by IN ('CLIENT', 'PROVIDER', 'SYSTEM')),
    cancellation_reason       text,
    rejection_reason          text,
    version                   integer      NOT NULL DEFAULT 0,
    created_at                timestamptz  NOT NULL DEFAULT now(),
    updated_at                timestamptz  NOT NULL DEFAULT now()
);
-- Um horario so pode ter um agendamento ativo (impede reserva dupla)
CREATE UNIQUE INDEX uq_appointments_active_slot ON appointments (slot_id)
    WHERE status IN ('pending', 'confirmed', 'completed', 'no_show');
-- Idempotencia: repetir a mesma tentativa nao cria outro agendamento
CREATE UNIQUE INDEX uq_appointments_idempotency ON appointments (client_id, idempotency_key)
    WHERE idempotency_key IS NOT NULL;
CREATE INDEX ix_appointments_client ON appointments (client_id, starts_at);
CREATE INDEX ix_appointments_status ON appointments (status, starts_at);

CREATE TABLE appointment_events (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    appointment_id  uuid        NOT NULL REFERENCES appointments (id),
    actor_user_id   uuid        NOT NULL REFERENCES users (id),
    event_type      varchar(40) NOT NULL,
    previous_status varchar(20),
    new_status      varchar(20),
    reason          text,
    created_at      timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_events_appointment ON appointment_events (appointment_id, created_at);

CREATE TABLE media (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    storage_key varchar(255) NOT NULL,
    mime_type   varchar(100) NOT NULL,
    size_bytes  bigint       NOT NULL,
    width       integer,
    height      integer,
    alt_text    varchar(255),
    uploaded_by uuid         NOT NULL REFERENCES users (id),
    created_at  timestamptz  NOT NULL DEFAULT now()
);

-- Uma unica linha de configuracao da Home
CREATE TABLE site_settings (
    id            smallint PRIMARY KEY CHECK (id = 1),
    hero_title    varchar(200) NOT NULL,
    hero_subtitle varchar(400) NOT NULL,
    hero_media_id uuid REFERENCES media (id),
    updated_by    uuid REFERENCES users (id),
    updated_at    timestamptz NOT NULL DEFAULT now()
);

INSERT INTO site_settings (id, hero_title, hero_subtitle)
VALUES (1, 'Sua bike ajustada ao seu corpo.',
        'Bikefit personalizado para mais conforto, desempenho e menos lesoes.');
