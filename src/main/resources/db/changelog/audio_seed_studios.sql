INSERT INTO audio_studio (canonical_name, rating, created_at, updated_at)
SELECT 'Дубляж', 5, CAST(strftime('%s', 'now') AS INTEGER) * 1000, CAST(strftime('%s', 'now') AS INTEGER) * 1000
WHERE NOT EXISTS (SELECT 1 FROM audio_studio WHERE canonical_name = 'Дубляж')
  AND NOT EXISTS (
      SELECT 1 FROM studio_alias WHERE normalized_key IN ('дубляж', 'мосфильм', 'mosfilm', 'дубляж мосфильм')
  );
INSERT INTO studio_alias (studio_id, alias, normalized_key)
SELECT s.id, a.alias, a.normalized_key
FROM audio_studio s,
     (SELECT 'Дубляж' AS alias, 'дубляж' AS normalized_key
      UNION ALL SELECT 'Мосфильм', 'мосфильм'
      UNION ALL SELECT 'Mosfilm', 'mosfilm'
      UNION ALL SELECT 'Дубляж Мосфильм', 'дубляж мосфильм') AS a
WHERE s.canonical_name = 'Дубляж'
  AND NOT EXISTS (SELECT 1 FROM studio_alias x WHERE x.normalized_key = a.normalized_key);

INSERT INTO audio_studio (canonical_name, rating, created_at, updated_at)
SELECT 'Red Head Sound', 5, CAST(strftime('%s', 'now') AS INTEGER) * 1000, CAST(strftime('%s', 'now') AS INTEGER) * 1000
WHERE NOT EXISTS (SELECT 1 FROM audio_studio WHERE canonical_name = 'Red Head Sound')
  AND NOT EXISTS (
      SELECT 1 FROM studio_alias
      WHERE normalized_key IN ('red head sound', 'rhs', 'redheadsound', 'ред хед саунд')
  );
INSERT INTO studio_alias (studio_id, alias, normalized_key)
SELECT s.id, a.alias, a.normalized_key
FROM audio_studio s,
     (SELECT 'Red Head Sound' AS alias, 'red head sound' AS normalized_key
      UNION ALL SELECT 'RHS', 'rhs'
      UNION ALL SELECT 'RedHeadSound', 'redheadsound'
      UNION ALL SELECT 'Ред Хед Саунд', 'ред хед саунд') AS a
WHERE s.canonical_name = 'Red Head Sound'
  AND NOT EXISTS (SELECT 1 FROM studio_alias x WHERE x.normalized_key = a.normalized_key);

INSERT INTO audio_studio (canonical_name, rating, created_at, updated_at)
SELECT 'Amedia', 5, CAST(strftime('%s', 'now') AS INTEGER) * 1000, CAST(strftime('%s', 'now') AS INTEGER) * 1000
WHERE NOT EXISTS (SELECT 1 FROM audio_studio WHERE canonical_name = 'Amedia')
  AND NOT EXISTS (
      SELECT 1 FROM studio_alias WHERE normalized_key IN ('amedia', 'амедиа', 'amedia tv')
  );
INSERT INTO studio_alias (studio_id, alias, normalized_key)
SELECT s.id, a.alias, a.normalized_key
FROM audio_studio s,
     (SELECT 'Amedia' AS alias, 'amedia' AS normalized_key
      UNION ALL SELECT 'Амедиа', 'амедиа'
      UNION ALL SELECT 'Amedia TV', 'amedia tv') AS a
WHERE s.canonical_name = 'Amedia'
  AND NOT EXISTS (SELECT 1 FROM studio_alias x WHERE x.normalized_key = a.normalized_key);

INSERT INTO audio_studio (canonical_name, rating, created_at, updated_at)
SELECT 'Студийная Банда', 5, CAST(strftime('%s', 'now') AS INTEGER) * 1000, CAST(strftime('%s', 'now') AS INTEGER) * 1000
WHERE NOT EXISTS (SELECT 1 FROM audio_studio WHERE canonical_name = 'Студийная Банда')
  AND NOT EXISTS (
      SELECT 1 FROM studio_alias WHERE normalized_key IN ('студийная банда', 'studio band')
  );
INSERT INTO studio_alias (studio_id, alias, normalized_key)
SELECT s.id, a.alias, a.normalized_key
FROM audio_studio s,
     (SELECT 'Студийная Банда' AS alias, 'студийная банда' AS normalized_key
      UNION ALL SELECT 'Studio Band', 'studio band') AS a
WHERE s.canonical_name = 'Студийная Банда'
  AND NOT EXISTS (SELECT 1 FROM studio_alias x WHERE x.normalized_key = a.normalized_key);

INSERT INTO audio_studio (canonical_name, rating, created_at, updated_at)
SELECT 'Flarrow Films', 5, CAST(strftime('%s', 'now') AS INTEGER) * 1000, CAST(strftime('%s', 'now') AS INTEGER) * 1000
WHERE NOT EXISTS (SELECT 1 FROM audio_studio WHERE canonical_name = 'Flarrow Films')
  AND NOT EXISTS (
      SELECT 1 FROM studio_alias
      WHERE normalized_key IN ('flarrow films', 'flarrow', 'flarrowfilms', 'фларроу фильмс')
  );
INSERT INTO studio_alias (studio_id, alias, normalized_key)
SELECT s.id, a.alias, a.normalized_key
FROM audio_studio s,
     (SELECT 'Flarrow Films' AS alias, 'flarrow films' AS normalized_key
      UNION ALL SELECT 'Flarrow', 'flarrow'
      UNION ALL SELECT 'FlarrowFilms', 'flarrowfilms'
      UNION ALL SELECT 'Фларроу Фильмс', 'фларроу фильмс') AS a
WHERE s.canonical_name = 'Flarrow Films'
  AND NOT EXISTS (SELECT 1 FROM studio_alias x WHERE x.normalized_key = a.normalized_key);

INSERT INTO audio_studio (canonical_name, rating, created_at, updated_at)
SELECT 'LostFilm', 4, CAST(strftime('%s', 'now') AS INTEGER) * 1000, CAST(strftime('%s', 'now') AS INTEGER) * 1000
WHERE NOT EXISTS (SELECT 1 FROM audio_studio WHERE canonical_name = 'LostFilm')
  AND NOT EXISTS (
      SELECT 1 FROM studio_alias
      WHERE normalized_key IN ('lostfilm', 'lostfilm tv', 'lostfilm hd', 'lostfilmhd', 'lostfilm mvo')
  );
INSERT INTO studio_alias (studio_id, alias, normalized_key)
SELECT s.id, a.alias, a.normalized_key
FROM audio_studio s,
     (SELECT 'LostFilm' AS alias, 'lostfilm' AS normalized_key
      UNION ALL SELECT 'LostFilm.TV', 'lostfilm tv'
      UNION ALL SELECT 'LostFilm HD', 'lostfilm hd'
      UNION ALL SELECT 'LostFilmHD', 'lostfilmhd'
      UNION ALL SELECT 'LostFilm MVO', 'lostfilm mvo') AS a
WHERE s.canonical_name = 'LostFilm'
  AND NOT EXISTS (SELECT 1 FROM studio_alias x WHERE x.normalized_key = a.normalized_key);

INSERT INTO audio_studio (canonical_name, rating, created_at, updated_at)
SELECT 'NewStudio', 4, CAST(strftime('%s', 'now') AS INTEGER) * 1000, CAST(strftime('%s', 'now') AS INTEGER) * 1000
WHERE NOT EXISTS (SELECT 1 FROM audio_studio WHERE canonical_name = 'NewStudio')
  AND NOT EXISTS (
      SELECT 1 FROM studio_alias WHERE normalized_key IN ('newstudio', 'new studio', 'newstudio tv')
  );
INSERT INTO studio_alias (studio_id, alias, normalized_key)
SELECT s.id, a.alias, a.normalized_key
FROM audio_studio s,
     (SELECT 'NewStudio' AS alias, 'newstudio' AS normalized_key
      UNION ALL SELECT 'New Studio', 'new studio'
      UNION ALL SELECT 'NewStudio.TV', 'newstudio tv') AS a
WHERE s.canonical_name = 'NewStudio'
  AND NOT EXISTS (SELECT 1 FROM studio_alias x WHERE x.normalized_key = a.normalized_key);

INSERT INTO audio_studio (canonical_name, rating, created_at, updated_at)
SELECT 'AniLibria', 4, CAST(strftime('%s', 'now') AS INTEGER) * 1000, CAST(strftime('%s', 'now') AS INTEGER) * 1000
WHERE NOT EXISTS (SELECT 1 FROM audio_studio WHERE canonical_name = 'AniLibria')
  AND NOT EXISTS (
      SELECT 1 FROM studio_alias WHERE normalized_key IN ('anilibria', 'anilibria tv')
  );
INSERT INTO studio_alias (studio_id, alias, normalized_key)
SELECT s.id, a.alias, a.normalized_key
FROM audio_studio s,
     (SELECT 'AniLibria' AS alias, 'anilibria' AS normalized_key
      UNION ALL SELECT 'AniLibria.TV', 'anilibria tv') AS a
WHERE s.canonical_name = 'AniLibria'
  AND NOT EXISTS (SELECT 1 FROM studio_alias x WHERE x.normalized_key = a.normalized_key);

INSERT INTO audio_studio (canonical_name, rating, created_at, updated_at)
SELECT 'AlexFilm', 3, CAST(strftime('%s', 'now') AS INTEGER) * 1000, CAST(strftime('%s', 'now') AS INTEGER) * 1000
WHERE NOT EXISTS (SELECT 1 FROM audio_studio WHERE canonical_name = 'AlexFilm')
  AND NOT EXISTS (
      SELECT 1 FROM studio_alias WHERE normalized_key IN ('alexfilm', 'alex film')
  );
INSERT INTO studio_alias (studio_id, alias, normalized_key)
SELECT s.id, a.alias, a.normalized_key
FROM audio_studio s,
     (SELECT 'AlexFilm' AS alias, 'alexfilm' AS normalized_key
      UNION ALL SELECT 'Alex Film', 'alex film') AS a
WHERE s.canonical_name = 'AlexFilm'
  AND NOT EXISTS (SELECT 1 FROM studio_alias x WHERE x.normalized_key = a.normalized_key);

INSERT INTO audio_studio (canonical_name, rating, created_at, updated_at)
SELECT 'BaibaKo', 3, CAST(strftime('%s', 'now') AS INTEGER) * 1000, CAST(strftime('%s', 'now') AS INTEGER) * 1000
WHERE NOT EXISTS (SELECT 1 FROM audio_studio WHERE canonical_name = 'BaibaKo')
  AND NOT EXISTS (
      SELECT 1 FROM studio_alias WHERE normalized_key IN ('baibako', 'baiba ko')
  );
INSERT INTO studio_alias (studio_id, alias, normalized_key)
SELECT s.id, a.alias, a.normalized_key
FROM audio_studio s,
     (SELECT 'BaibaKo' AS alias, 'baibako' AS normalized_key
      UNION ALL SELECT 'Baiba Ko', 'baiba ko') AS a
WHERE s.canonical_name = 'BaibaKo'
  AND NOT EXISTS (SELECT 1 FROM studio_alias x WHERE x.normalized_key = a.normalized_key);

INSERT INTO audio_studio (canonical_name, rating, created_at, updated_at)
SELECT 'HDrezka Studio', 1, CAST(strftime('%s', 'now') AS INTEGER) * 1000, CAST(strftime('%s', 'now') AS INTEGER) * 1000
WHERE NOT EXISTS (SELECT 1 FROM audio_studio WHERE canonical_name = 'HDrezka Studio')
  AND NOT EXISTS (
      SELECT 1 FROM studio_alias
      WHERE normalized_key IN ('hdrezka studio', 'hdrezka', 'rezka', 'hdrezka mvo')
  );
INSERT INTO studio_alias (studio_id, alias, normalized_key)
SELECT s.id, a.alias, a.normalized_key
FROM audio_studio s,
     (SELECT 'HDrezka Studio' AS alias, 'hdrezka studio' AS normalized_key
      UNION ALL SELECT 'HDrezka', 'hdrezka'
      UNION ALL SELECT 'Rezka', 'rezka'
      UNION ALL SELECT 'HDrezka MVO', 'hdrezka mvo') AS a
WHERE s.canonical_name = 'HDrezka Studio'
  AND NOT EXISTS (SELECT 1 FROM studio_alias x WHERE x.normalized_key = a.normalized_key);

INSERT INTO audio_studio (canonical_name, rating, created_at, updated_at)
SELECT 'Jaskier', 1, CAST(strftime('%s', 'now') AS INTEGER) * 1000, CAST(strftime('%s', 'now') AS INTEGER) * 1000
WHERE NOT EXISTS (SELECT 1 FROM audio_studio WHERE canonical_name = 'Jaskier')
  AND NOT EXISTS (
      SELECT 1 FROM studio_alias WHERE normalized_key IN ('jaskier', 'jaskier mvo')
  );
INSERT INTO studio_alias (studio_id, alias, normalized_key)
SELECT s.id, a.alias, a.normalized_key
FROM audio_studio s,
     (SELECT 'Jaskier' AS alias, 'jaskier' AS normalized_key
      UNION ALL SELECT 'Jaskier MVO', 'jaskier mvo') AS a
WHERE s.canonical_name = 'Jaskier'
  AND NOT EXISTS (SELECT 1 FROM studio_alias x WHERE x.normalized_key = a.normalized_key);

INSERT INTO audio_studio (canonical_name, rating, created_at, updated_at)
SELECT 'IdeaFilm', 1, CAST(strftime('%s', 'now') AS INTEGER) * 1000, CAST(strftime('%s', 'now') AS INTEGER) * 1000
WHERE NOT EXISTS (SELECT 1 FROM audio_studio WHERE canonical_name = 'IdeaFilm')
  AND NOT EXISTS (
      SELECT 1 FROM studio_alias WHERE normalized_key IN ('ideafilm', 'idea film', 'ideafilm mvo')
  );
INSERT INTO studio_alias (studio_id, alias, normalized_key)
SELECT s.id, a.alias, a.normalized_key
FROM audio_studio s,
     (SELECT 'IdeaFilm' AS alias, 'ideafilm' AS normalized_key
      UNION ALL SELECT 'Idea Film', 'idea film'
      UNION ALL SELECT 'IdeaFilm MVO', 'ideafilm mvo') AS a
WHERE s.canonical_name = 'IdeaFilm'
  AND NOT EXISTS (SELECT 1 FROM studio_alias x WHERE x.normalized_key = a.normalized_key);

INSERT INTO audio_studio (canonical_name, rating, created_at, updated_at)
SELECT 'Кубик в Кубе', 1, CAST(strftime('%s', 'now') AS INTEGER) * 1000, CAST(strftime('%s', 'now') AS INTEGER) * 1000
WHERE NOT EXISTS (SELECT 1 FROM audio_studio WHERE canonical_name = 'Кубик в Кубе')
  AND NOT EXISTS (
      SELECT 1 FROM studio_alias WHERE normalized_key IN ('кубик в кубе', 'kubik v kube', 'kubikvkube')
  );
INSERT INTO studio_alias (studio_id, alias, normalized_key)
SELECT s.id, a.alias, a.normalized_key
FROM audio_studio s,
     (SELECT 'Кубик в Кубе' AS alias, 'кубик в кубе' AS normalized_key
      UNION ALL SELECT 'Kubik v Kube', 'kubik v kube'
      UNION ALL SELECT 'Kubikvkube', 'kubikvkube') AS a
WHERE s.canonical_name = 'Кубик в Кубе'
  AND NOT EXISTS (SELECT 1 FROM studio_alias x WHERE x.normalized_key = a.normalized_key);

INSERT INTO audio_studio (canonical_name, rating, created_at, updated_at)
SELECT 'Goblin', 1, CAST(strftime('%s', 'now') AS INTEGER) * 1000, CAST(strftime('%s', 'now') AS INTEGER) * 1000
WHERE NOT EXISTS (SELECT 1 FROM audio_studio WHERE canonical_name = 'Goblin')
  AND NOT EXISTS (
      SELECT 1 FROM studio_alias WHERE normalized_key IN ('goblin', 'гоблин', 'пучков')
  );
INSERT INTO studio_alias (studio_id, alias, normalized_key)
SELECT s.id, a.alias, a.normalized_key
FROM audio_studio s,
     (SELECT 'Goblin' AS alias, 'goblin' AS normalized_key
      UNION ALL SELECT 'Гоблин', 'гоблин'
      UNION ALL SELECT 'Пучков', 'пучков') AS a
WHERE s.canonical_name = 'Goblin'
  AND NOT EXISTS (SELECT 1 FROM studio_alias x WHERE x.normalized_key = a.normalized_key);

INSERT INTO audio_studio (canonical_name, rating, created_at, updated_at)
SELECT 'Кириллица', 1, CAST(strftime('%s', 'now') AS INTEGER) * 1000, CAST(strftime('%s', 'now') AS INTEGER) * 1000
WHERE NOT EXISTS (SELECT 1 FROM audio_studio WHERE canonical_name = 'Кириллица')
  AND NOT EXISTS (
      SELECT 1 FROM studio_alias WHERE normalized_key IN ('кириллица', 'kirillica')
  );
INSERT INTO studio_alias (studio_id, alias, normalized_key)
SELECT s.id, a.alias, a.normalized_key
FROM audio_studio s,
     (SELECT 'Кириллица' AS alias, 'кириллица' AS normalized_key
      UNION ALL SELECT 'Kirillica', 'kirillica') AS a
WHERE s.canonical_name = 'Кириллица'
  AND NOT EXISTS (SELECT 1 FROM studio_alias x WHERE x.normalized_key = a.normalized_key);

INSERT INTO audio_studio (canonical_name, rating, created_at, updated_at)
SELECT 'Plushkin', 1, CAST(strftime('%s', 'now') AS INTEGER) * 1000, CAST(strftime('%s', 'now') AS INTEGER) * 1000
WHERE NOT EXISTS (SELECT 1 FROM audio_studio WHERE canonical_name = 'Plushkin')
  AND NOT EXISTS (
      SELECT 1 FROM studio_alias WHERE normalized_key IN ('plushkin', 'плюшкин')
  );
INSERT INTO studio_alias (studio_id, alias, normalized_key)
SELECT s.id, a.alias, a.normalized_key
FROM audio_studio s,
     (SELECT 'Plushkin' AS alias, 'plushkin' AS normalized_key
      UNION ALL SELECT 'Плюшкин', 'плюшкин') AS a
WHERE s.canonical_name = 'Plushkin'
  AND NOT EXISTS (SELECT 1 FROM studio_alias x WHERE x.normalized_key = a.normalized_key);

INSERT INTO audio_studio (canonical_name, rating, created_at, updated_at)
SELECT 'Pazl Voice', 1, CAST(strftime('%s', 'now') AS INTEGER) * 1000, CAST(strftime('%s', 'now') AS INTEGER) * 1000
WHERE NOT EXISTS (SELECT 1 FROM audio_studio WHERE canonical_name = 'Pazl Voice')
  AND NOT EXISTS (
      SELECT 1 FROM studio_alias WHERE normalized_key IN ('pazl voice', 'pazl', 'пазл войс')
  );
INSERT INTO studio_alias (studio_id, alias, normalized_key)
SELECT s.id, a.alias, a.normalized_key
FROM audio_studio s,
     (SELECT 'Pazl Voice' AS alias, 'pazl voice' AS normalized_key
      UNION ALL SELECT 'Pazl', 'pazl'
      UNION ALL SELECT 'Пазл Войс', 'пазл войс') AS a
WHERE s.canonical_name = 'Pazl Voice'
  AND NOT EXISTS (SELECT 1 FROM studio_alias x WHERE x.normalized_key = a.normalized_key);

INSERT INTO audio_studio (canonical_name, rating, created_at, updated_at)
SELECT 'TVShows', 1, CAST(strftime('%s', 'now') AS INTEGER) * 1000, CAST(strftime('%s', 'now') AS INTEGER) * 1000
WHERE NOT EXISTS (SELECT 1 FROM audio_studio WHERE canonical_name = 'TVShows')
  AND NOT EXISTS (
      SELECT 1 FROM studio_alias WHERE normalized_key IN ('tvshows', 'tvshows mvo')
  );
INSERT INTO studio_alias (studio_id, alias, normalized_key)
SELECT s.id, a.alias, a.normalized_key
FROM audio_studio s,
     (SELECT 'TVShows' AS alias, 'tvshows' AS normalized_key
      UNION ALL SELECT 'TVShows MVO', 'tvshows mvo') AS a
WHERE s.canonical_name = 'TVShows'
  AND NOT EXISTS (SELECT 1 FROM studio_alias x WHERE x.normalized_key = a.normalized_key);
