-- the homepage's treatment cards, which admins edit; seeded with the copy that used to be in the frontend
CREATE TABLE home_card (
    id            UUID PRIMARY KEY,
    title_en      VARCHAR(120) NOT NULL,
    title_fr      VARCHAR(120),
    text_en       VARCHAR(500) NOT NULL,
    text_fr       VARCHAR(500),
    display_order INTEGER NOT NULL,             -- lowest first
    visible       BOOLEAN NOT NULL DEFAULT TRUE,
    version       INTEGER NOT NULL DEFAULT 0
);

INSERT INTO home_card (id, title_en, title_fr, text_en, text_fr, display_order) VALUES
    (gen_random_uuid(), 'Facials', 'Soins du visage',
     'Cleansing, exfoliation and a mask suited to your skin, with a sculpting or dermaplaning option.',
     'Nettoyage, exfoliation et masque adaptés à votre peau, avec option sculptante ou dermaplaning.', 0),
    (gen_random_uuid(), 'Waxing', 'Épilation à la cire',
     'Bikini, Brazilian, legs, arms and underarms, done with precision and care.',
     'Bikini, brésilien, jambes, bras et aisselles, réalisés avec précision et douceur.', 1),
    (gen_random_uuid(), 'Brows', 'Sourcils',
     'Careful shaping for defined brows that naturally frame your eyes.',
     'Mise en forme soignée pour des sourcils définis qui encadrent naturellement le regard.', 2);
