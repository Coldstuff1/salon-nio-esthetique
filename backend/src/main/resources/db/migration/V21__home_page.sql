-- the homepage's own text, which admins edit; a single row, seeded with the copy that used to be in the frontend
CREATE TABLE home_page (
    id         INTEGER PRIMARY KEY CHECK (id = 1),
    summary_en VARCHAR(500) NOT NULL,
    summary_fr VARCHAR(500),
    version    INTEGER NOT NULL DEFAULT 0
);

INSERT INTO home_page (id, summary_en, summary_fr) VALUES
    (1,
     'A cozy space to care for your skin: facials, waxing and brow styling, with gentle products and personal attention.',
     'Un espace douillet pour prendre soin de votre peau : soins du visage, épilation à la cire et mise en beauté des sourcils, avec des produits doux et une attention personnalisée.');
