INSERT INTO audio_studio (canonical_name, rating, created_at, updated_at)
SELECT 'Dragon Money Studio', 5, CAST(strftime('%s', 'now') AS INTEGER) * 1000, CAST(strftime('%s', 'now') AS INTEGER) * 1000
WHERE NOT EXISTS (SELECT 1 FROM audio_studio WHERE canonical_name = 'Dragon Money Studio')
  AND NOT EXISTS (
      SELECT 1 FROM studio_alias
      WHERE normalized_key IN ('dragon money studio', 'dragon money', 'dragonmoney')
  );

UPDATE audio_studio
SET rating = 5,
    updated_at = CAST(strftime('%s', 'now') AS INTEGER) * 1000
WHERE canonical_name = 'Dragon Money Studio';

DELETE FROM studio_alias
WHERE (normalized_key LIKE '%dragon money%' OR normalized_key LIKE '%dragonmoney%')
  AND studio_id <> (SELECT id FROM audio_studio WHERE canonical_name = 'Dragon Money Studio')
  AND EXISTS (SELECT 1 FROM audio_studio WHERE canonical_name = 'Dragon Money Studio')
  AND EXISTS (
      SELECT 1 FROM studio_alias t
      WHERE t.studio_id = (SELECT id FROM audio_studio WHERE canonical_name = 'Dragon Money Studio')
        AND t.normalized_key = studio_alias.normalized_key
  );

UPDATE studio_alias
SET studio_id = (SELECT id FROM audio_studio WHERE canonical_name = 'Dragon Money Studio')
WHERE (normalized_key LIKE '%dragon money%' OR normalized_key LIKE '%dragonmoney%')
  AND studio_id <> (SELECT id FROM audio_studio WHERE canonical_name = 'Dragon Money Studio')
  AND EXISTS (SELECT 1 FROM audio_studio WHERE canonical_name = 'Dragon Money Studio');

INSERT INTO studio_alias (studio_id, alias, normalized_key)
SELECT s.id, a.alias, a.normalized_key
FROM audio_studio s,
     (SELECT 'Dragon Money Studio' AS alias, 'dragon money studio' AS normalized_key
      UNION ALL SELECT 'Dragon Money', 'dragon money'
      UNION ALL SELECT 'DragonMoney', 'dragonmoney'
      UNION ALL SELECT 'Дубляж от Dragon Money Studio', 'дубляж от dragon money studio') AS a
WHERE s.canonical_name = 'Dragon Money Studio'
  AND NOT EXISTS (
      SELECT 1 FROM studio_alias x
      WHERE x.studio_id = s.id AND x.normalized_key = a.normalized_key
  );
