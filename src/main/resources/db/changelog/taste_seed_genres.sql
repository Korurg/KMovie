INSERT INTO taste_property (id, code, name_ru, name_en, kind) VALUES
    (1, 'action', 'Боевик и экшен', 'Action', 'GENRE'),
    (2, 'adventure', 'Приключения', 'Adventure', 'GENRE'),
    (3, 'comedy', 'Комедия', 'Comedy', 'GENRE'),
    (4, 'drama', 'Драма', 'Drama', 'GENRE'),
    (5, 'romance', 'Романтика', 'Romance', 'GENRE'),
    (6, 'horror', 'Ужасы', 'Horror', 'GENRE'),
    (7, 'thriller', 'Триллер и напряжение', 'Thriller', 'GENRE'),
    (8, 'mystery', 'Детектив и загадка', 'Mystery', 'GENRE'),
    (9, 'crime', 'Криминал', 'Crime', 'GENRE'),
    (10, 'sci_fi', 'Научная фантастика', 'Sci-fi', 'GENRE'),
    (11, 'fantasy', 'Фэнтези', 'Fantasy', 'GENRE'),
    (12, 'animation', 'Анимация', 'Animation', 'GENRE'),
    (13, 'family_film', 'Семейное кино', 'Family film', 'GENRE'),
    (14, 'documentary', 'Документальное', 'Documentary', 'GENRE'),
    (15, 'war', 'Война', 'War', 'GENRE'),
    (16, 'western', 'Вестерн', 'Western', 'GENRE'),
    (17, 'musical', 'Мюзиклы', 'Musicals', 'GENRE');

INSERT INTO taste_statement (id, property_id, delta) VALUES (101, 1, 2);
INSERT INTO taste_statement (id, property_id, delta) VALUES (102, 1, 1);
INSERT INTO taste_statement (id, property_id, delta) VALUES (103, 1, -2);
INSERT INTO taste_statement (id, property_id, delta) VALUES (104, 1, -1);
INSERT INTO taste_statement (id, property_id, delta) VALUES (201, 2, 2);
INSERT INTO taste_statement (id, property_id, delta) VALUES (202, 2, 1);
INSERT INTO taste_statement (id, property_id, delta) VALUES (203, 2, -2);
INSERT INTO taste_statement (id, property_id, delta) VALUES (204, 2, -1);
INSERT INTO taste_statement (id, property_id, delta) VALUES (301, 3, 2);
INSERT INTO taste_statement (id, property_id, delta) VALUES (302, 3, 1);
INSERT INTO taste_statement (id, property_id, delta) VALUES (303, 3, -2);
INSERT INTO taste_statement (id, property_id, delta) VALUES (304, 3, -1);
INSERT INTO taste_statement (id, property_id, delta) VALUES (401, 4, 2);
INSERT INTO taste_statement (id, property_id, delta) VALUES (402, 4, 1);
INSERT INTO taste_statement (id, property_id, delta) VALUES (403, 4, -2);
INSERT INTO taste_statement (id, property_id, delta) VALUES (404, 4, -1);
INSERT INTO taste_statement (id, property_id, delta) VALUES (501, 5, 2);
INSERT INTO taste_statement (id, property_id, delta) VALUES (502, 5, 1);
INSERT INTO taste_statement (id, property_id, delta) VALUES (503, 5, -2);
INSERT INTO taste_statement (id, property_id, delta) VALUES (504, 5, -1);
INSERT INTO taste_statement (id, property_id, delta) VALUES (601, 6, 2);
INSERT INTO taste_statement (id, property_id, delta) VALUES (602, 6, 1);
INSERT INTO taste_statement (id, property_id, delta) VALUES (603, 6, -2);
INSERT INTO taste_statement (id, property_id, delta) VALUES (604, 6, -1);
INSERT INTO taste_statement (id, property_id, delta) VALUES (701, 7, 2);
INSERT INTO taste_statement (id, property_id, delta) VALUES (702, 7, 1);
INSERT INTO taste_statement (id, property_id, delta) VALUES (703, 7, -2);
INSERT INTO taste_statement (id, property_id, delta) VALUES (704, 7, -1);
INSERT INTO taste_statement (id, property_id, delta) VALUES (801, 8, 2);
INSERT INTO taste_statement (id, property_id, delta) VALUES (802, 8, 1);
INSERT INTO taste_statement (id, property_id, delta) VALUES (803, 8, -2);
INSERT INTO taste_statement (id, property_id, delta) VALUES (804, 8, -1);
INSERT INTO taste_statement (id, property_id, delta) VALUES (901, 9, 2);
INSERT INTO taste_statement (id, property_id, delta) VALUES (902, 9, 1);
INSERT INTO taste_statement (id, property_id, delta) VALUES (903, 9, -2);
INSERT INTO taste_statement (id, property_id, delta) VALUES (904, 9, -1);
INSERT INTO taste_statement (id, property_id, delta) VALUES (1001, 10, 2);
INSERT INTO taste_statement (id, property_id, delta) VALUES (1002, 10, 1);
INSERT INTO taste_statement (id, property_id, delta) VALUES (1003, 10, -2);
INSERT INTO taste_statement (id, property_id, delta) VALUES (1004, 10, -1);
INSERT INTO taste_statement (id, property_id, delta) VALUES (1101, 11, 2);
INSERT INTO taste_statement (id, property_id, delta) VALUES (1102, 11, 1);
INSERT INTO taste_statement (id, property_id, delta) VALUES (1103, 11, -2);
INSERT INTO taste_statement (id, property_id, delta) VALUES (1104, 11, -1);
INSERT INTO taste_statement (id, property_id, delta) VALUES (1201, 12, 2);
INSERT INTO taste_statement (id, property_id, delta) VALUES (1202, 12, 1);
INSERT INTO taste_statement (id, property_id, delta) VALUES (1203, 12, -2);
INSERT INTO taste_statement (id, property_id, delta) VALUES (1204, 12, -1);
INSERT INTO taste_statement (id, property_id, delta) VALUES (1301, 13, 2);
INSERT INTO taste_statement (id, property_id, delta) VALUES (1302, 13, 1);
INSERT INTO taste_statement (id, property_id, delta) VALUES (1303, 13, -2);
INSERT INTO taste_statement (id, property_id, delta) VALUES (1304, 13, -1);
INSERT INTO taste_statement (id, property_id, delta) VALUES (1401, 14, 2);
INSERT INTO taste_statement (id, property_id, delta) VALUES (1402, 14, 1);
INSERT INTO taste_statement (id, property_id, delta) VALUES (1403, 14, -2);
INSERT INTO taste_statement (id, property_id, delta) VALUES (1404, 14, -1);
INSERT INTO taste_statement (id, property_id, delta) VALUES (1501, 15, 2);
INSERT INTO taste_statement (id, property_id, delta) VALUES (1502, 15, 1);
INSERT INTO taste_statement (id, property_id, delta) VALUES (1503, 15, -2);
INSERT INTO taste_statement (id, property_id, delta) VALUES (1504, 15, -1);
INSERT INTO taste_statement (id, property_id, delta) VALUES (1601, 16, 2);
INSERT INTO taste_statement (id, property_id, delta) VALUES (1602, 16, 1);
INSERT INTO taste_statement (id, property_id, delta) VALUES (1603, 16, -2);
INSERT INTO taste_statement (id, property_id, delta) VALUES (1604, 16, -1);
INSERT INTO taste_statement (id, property_id, delta) VALUES (1701, 17, 2);
INSERT INTO taste_statement (id, property_id, delta) VALUES (1702, 17, 1);
INSERT INTO taste_statement (id, property_id, delta) VALUES (1703, 17, -2);
INSERT INTO taste_statement (id, property_id, delta) VALUES (1704, 17, -1);

INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (101, 'RU', 'Хорошо, что в фильме много экшена'), (101, 'EN', 'It is good that the film has a lot of action');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (102, 'RU', 'Хорошо, что в фильме есть погони и драки'), (102, 'EN', 'It is good that the film has chases and fights');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (103, 'RU', 'Жаль, что в фильме слишком много экшена'), (103, 'EN', 'It is a pity that the film has too much action');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (104, 'RU', 'Жаль, что в фильме есть драки и погони'), (104, 'EN', 'It is a pity that the film has fights and chases');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (201, 'RU', 'Хорошо, что в фильме есть приключения'), (201, 'EN', 'It is good that the film has an adventure');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (202, 'RU', 'Хорошо, что герои отправляются в путешествие'), (202, 'EN', 'It is good that the heroes go on a journey');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (203, 'RU', 'Жаль, что в фильме так много приключений'), (203, 'EN', 'It is a pity that the film has so much adventure');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (204, 'RU', 'Жаль, что в фильме есть приключенческая линия'), (204, 'EN', 'It is a pity that the film has an adventure storyline');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (301, 'RU', 'Хорошо, что в фильме много шуток'), (301, 'EN', 'It is good that the film has a lot of jokes');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (302, 'RU', 'Хорошо, что юмор в фильме лёгкий и добрый'), (302, 'EN', 'It is good that the humour in the film is light and kind');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (303, 'RU', 'Жаль, что в фильме слишком много шуток'), (303, 'EN', 'It is a pity that the film has too many jokes');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (304, 'RU', 'Жаль, что фильм пытается смешить'), (304, 'EN', 'It is a pity that the film tries to be funny');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (401, 'RU', 'Хорошо, что в фильме есть драма'), (401, 'EN', 'It is good that the film has drama');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (402, 'RU', 'Хорошо, что в фильме есть сильные эмоциональные сцены'), (402, 'EN', 'It is good that the film has strong emotional scenes');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (403, 'RU', 'Жаль, что в фильме слишком много драмы'), (403, 'EN', 'It is a pity that the film has too much drama');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (404, 'RU', 'Жаль, что фильм такой драматичный'), (404, 'EN', 'It is a pity that the film is so dramatic');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (501, 'RU', 'Хорошо, что в фильме есть романтика'), (501, 'EN', 'It is good that the film has romance');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (502, 'RU', 'Хорошо, что в фильме есть романтическая линия'), (502, 'EN', 'It is good that the film has a romantic storyline');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (503, 'RU', 'Жаль, что в фильме слишком много романтики'), (503, 'EN', 'It is a pity that the film has too much romance');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (504, 'RU', 'Жаль, что в фильме есть романтическая линия'), (504, 'EN', 'It is a pity that the film has a romantic storyline');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (601, 'RU', 'Хорошо, что в фильме есть пугающие моменты'), (601, 'EN', 'It is good that the film has scary moments');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (602, 'RU', 'Хорошо, что фильм пугает'), (602, 'EN', 'It is good that the film is scary');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (603, 'RU', 'Жаль, что в фильме много пугающих моментов'), (603, 'EN', 'It is a pity that the film has many scary moments');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (604, 'RU', 'Жаль, что фильм пытается напугать'), (604, 'EN', 'It is a pity that the film tries to scare');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (701, 'RU', 'Хорошо, что в фильме есть напряжение'), (701, 'EN', 'It is good that the film has tension');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (702, 'RU', 'Хорошо, что фильм держит в напряжении'), (702, 'EN', 'It is good that the film keeps you in suspense');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (703, 'RU', 'Жаль, что в фильме слишком много напряжения'), (703, 'EN', 'It is a pity that the film has too much tension');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (704, 'RU', 'Жаль, что в фильме есть напряжение'), (704, 'EN', 'It is a pity that the film has tension');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (801, 'RU', 'Хорошо, что в фильме есть загадка'), (801, 'EN', 'It is good that the film has a mystery');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (802, 'RU', 'Хорошо, что загадку можно разгадывать вместе с героями'), (802, 'EN', 'It is good that the mystery can be solved together with the heroes');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (803, 'RU', 'Жаль, что в фильме слишком много загадок'), (803, 'EN', 'It is a pity that the film has too many mysteries');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (804, 'RU', 'Жаль, что фильм заставляет разгадывать загадки'), (804, 'EN', 'It is a pity that the film makes you solve mysteries');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (901, 'RU', 'Хорошо, что в фильме есть криминальная история'), (901, 'EN', 'It is good that the film has a crime story');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (902, 'RU', 'Хорошо, что в фильме есть преступники и расследования'), (902, 'EN', 'It is good that the film has criminals and investigations');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (903, 'RU', 'Жаль, что в фильме слишком много криминала'), (903, 'EN', 'It is a pity that the film has too much crime');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (904, 'RU', 'Жаль, что в фильме есть криминальная линия'), (904, 'EN', 'It is a pity that the film has a crime storyline');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (1001, 'RU', 'Хорошо, что это научная фантастика'), (1001, 'EN', 'It is good that this is science fiction');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (1002, 'RU', 'Хорошо, что в фильме есть научно-фантастические допущения'), (1002, 'EN', 'It is good that the film has science-fiction premises');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (1003, 'RU', 'Жаль, что это научная фантастика'), (1003, 'EN', 'It is a pity that this is science fiction');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (1004, 'RU', 'Жаль, что в фильме есть научно-фантастические допущения'), (1004, 'EN', 'It is a pity that the film has science-fiction premises');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (1101, 'RU', 'Хорошо, что это фэнтези'), (1101, 'EN', 'It is good that this is fantasy');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (1102, 'RU', 'Хорошо, что в фильме есть магия и волшебство'), (1102, 'EN', 'It is good that the film has magic and sorcery');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (1103, 'RU', 'Жаль, что это фэнтези'), (1103, 'EN', 'It is a pity that this is fantasy');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (1104, 'RU', 'Жаль, что в фильме есть магия и волшебство'), (1104, 'EN', 'It is a pity that the film has magic and sorcery');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (1201, 'RU', 'Хорошо, что фильм анимационный'), (1201, 'EN', 'It is good that the film is animated');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (1202, 'RU', 'Хорошо, что это анимационная история'), (1202, 'EN', 'It is good that this is an animated story');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (1203, 'RU', 'Жаль, что фильм анимационный'), (1203, 'EN', 'It is a pity that the film is animated');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (1204, 'RU', 'Жаль, что выбрана анимация, а не игровое кино'), (1204, 'EN', 'It is a pity that animation was chosen instead of live action');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (1301, 'RU', 'Хорошо, что это семейное кино'), (1301, 'EN', 'It is good that this is a family film');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (1302, 'RU', 'Хорошо, что фильм можно смотреть всей семьёй'), (1302, 'EN', 'It is good that the film can be watched by the whole family');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (1303, 'RU', 'Жаль, что это семейное кино'), (1303, 'EN', 'It is a pity that this is a family film');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (1304, 'RU', 'Жаль, что фильм рассчитан на семейный просмотр'), (1304, 'EN', 'It is a pity that the film is made for family viewing');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (1401, 'RU', 'Хорошо, что это документальное кино'), (1401, 'EN', 'It is good that this is a documentary');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (1402, 'RU', 'Хорошо, что из фильма можно узнать что-то новое'), (1402, 'EN', 'It is good that the film can teach something new');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (1403, 'RU', 'Жаль, что это документальное кино'), (1403, 'EN', 'It is a pity that this is a documentary');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (1404, 'RU', 'Жаль, что фильм документальный, а не игровой'), (1404, 'EN', 'It is a pity that the film is a documentary rather than fiction');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (1501, 'RU', 'Хорошо, что в фильме есть военная тема'), (1501, 'EN', 'It is good that the film has a war theme');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (1502, 'RU', 'Хорошо, что фильм рассказывает о войне'), (1502, 'EN', 'It is good that the film tells about war');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (1503, 'RU', 'Жаль, что в фильме слишком много войны'), (1503, 'EN', 'It is a pity that the film has too much war');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (1504, 'RU', 'Жаль, что в фильме есть военная тема'), (1504, 'EN', 'It is a pity that the film has a war theme');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (1601, 'RU', 'Хорошо, что это вестерн'), (1601, 'EN', 'It is good that this is a western');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (1602, 'RU', 'Хорошо, что в фильме есть атмосфера Дикого Запада'), (1602, 'EN', 'It is good that the film has the atmosphere of the Wild West');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (1603, 'RU', 'Жаль, что это вестерн'), (1603, 'EN', 'It is a pity that this is a western');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (1604, 'RU', 'Жаль, что в фильме есть атмосфера Дикого Запада'), (1604, 'EN', 'It is a pity that the film has the atmosphere of the Wild West');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (1701, 'RU', 'Хорошо, что это мюзикл'), (1701, 'EN', 'It is good that this is a musical');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (1702, 'RU', 'Хорошо, что герои поют и танцуют по ходу истории'), (1702, 'EN', 'It is good that the heroes sing and dance throughout the story');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (1703, 'RU', 'Жаль, что это мюзикл'), (1703, 'EN', 'It is a pity that this is a musical');
INSERT INTO taste_statement_translation (statement_id, language, text) VALUES (1704, 'RU', 'Жаль, что в фильме есть музыкальные номера'), (1704, 'EN', 'It is a pity that the film has musical numbers');

INSERT INTO taste_statement_genre (statement_id, media_type, tmdb_genre_id) SELECT id, 'MOVIE', 28 FROM taste_statement WHERE property_id = 1;
INSERT INTO taste_statement_genre (statement_id, media_type, tmdb_genre_id) SELECT id, 'TV', 10759 FROM taste_statement WHERE property_id = 1;
INSERT INTO taste_statement_genre (statement_id, media_type, tmdb_genre_id) SELECT id, 'MOVIE', 12 FROM taste_statement WHERE property_id = 2;
INSERT INTO taste_statement_genre (statement_id, media_type, tmdb_genre_id) SELECT id, 'TV', 10759 FROM taste_statement WHERE property_id = 2;
INSERT INTO taste_statement_genre (statement_id, media_type, tmdb_genre_id) SELECT id, 'MOVIE', 35 FROM taste_statement WHERE property_id = 3;
INSERT INTO taste_statement_genre (statement_id, media_type, tmdb_genre_id) SELECT id, 'TV', 35 FROM taste_statement WHERE property_id = 3;
INSERT INTO taste_statement_genre (statement_id, media_type, tmdb_genre_id) SELECT id, 'MOVIE', 18 FROM taste_statement WHERE property_id = 4;
INSERT INTO taste_statement_genre (statement_id, media_type, tmdb_genre_id) SELECT id, 'TV', 18 FROM taste_statement WHERE property_id = 4;
INSERT INTO taste_statement_genre (statement_id, media_type, tmdb_genre_id) SELECT id, 'MOVIE', 10749 FROM taste_statement WHERE property_id = 5;
INSERT INTO taste_statement_genre (statement_id, media_type, tmdb_genre_id) SELECT id, 'MOVIE', 27 FROM taste_statement WHERE property_id = 6;
INSERT INTO taste_statement_genre (statement_id, media_type, tmdb_genre_id) SELECT id, 'MOVIE', 53 FROM taste_statement WHERE property_id = 7;
INSERT INTO taste_statement_genre (statement_id, media_type, tmdb_genre_id) SELECT id, 'TV', 80 FROM taste_statement WHERE property_id = 7;
INSERT INTO taste_statement_genre (statement_id, media_type, tmdb_genre_id) SELECT id, 'TV', 9648 FROM taste_statement WHERE property_id = 7;
INSERT INTO taste_statement_genre (statement_id, media_type, tmdb_genre_id) SELECT id, 'MOVIE', 9648 FROM taste_statement WHERE property_id = 8;
INSERT INTO taste_statement_genre (statement_id, media_type, tmdb_genre_id) SELECT id, 'TV', 9648 FROM taste_statement WHERE property_id = 8;
INSERT INTO taste_statement_genre (statement_id, media_type, tmdb_genre_id) SELECT id, 'MOVIE', 80 FROM taste_statement WHERE property_id = 9;
INSERT INTO taste_statement_genre (statement_id, media_type, tmdb_genre_id) SELECT id, 'TV', 80 FROM taste_statement WHERE property_id = 9;
INSERT INTO taste_statement_genre (statement_id, media_type, tmdb_genre_id) SELECT id, 'MOVIE', 878 FROM taste_statement WHERE property_id = 10;
INSERT INTO taste_statement_genre (statement_id, media_type, tmdb_genre_id) SELECT id, 'TV', 10765 FROM taste_statement WHERE property_id = 10;
INSERT INTO taste_statement_genre (statement_id, media_type, tmdb_genre_id) SELECT id, 'MOVIE', 14 FROM taste_statement WHERE property_id = 11;
INSERT INTO taste_statement_genre (statement_id, media_type, tmdb_genre_id) SELECT id, 'TV', 10765 FROM taste_statement WHERE property_id = 11;
INSERT INTO taste_statement_genre (statement_id, media_type, tmdb_genre_id) SELECT id, 'MOVIE', 16 FROM taste_statement WHERE property_id = 12;
INSERT INTO taste_statement_genre (statement_id, media_type, tmdb_genre_id) SELECT id, 'TV', 16 FROM taste_statement WHERE property_id = 12;
INSERT INTO taste_statement_genre (statement_id, media_type, tmdb_genre_id) SELECT id, 'MOVIE', 10751 FROM taste_statement WHERE property_id = 13;
INSERT INTO taste_statement_genre (statement_id, media_type, tmdb_genre_id) SELECT id, 'TV', 10751 FROM taste_statement WHERE property_id = 13;
INSERT INTO taste_statement_genre (statement_id, media_type, tmdb_genre_id) SELECT id, 'TV', 10762 FROM taste_statement WHERE property_id = 13;
INSERT INTO taste_statement_genre (statement_id, media_type, tmdb_genre_id) SELECT id, 'MOVIE', 99 FROM taste_statement WHERE property_id = 14;
INSERT INTO taste_statement_genre (statement_id, media_type, tmdb_genre_id) SELECT id, 'TV', 99 FROM taste_statement WHERE property_id = 14;
INSERT INTO taste_statement_genre (statement_id, media_type, tmdb_genre_id) SELECT id, 'MOVIE', 10752 FROM taste_statement WHERE property_id = 15;
INSERT INTO taste_statement_genre (statement_id, media_type, tmdb_genre_id) SELECT id, 'TV', 10768 FROM taste_statement WHERE property_id = 15;
INSERT INTO taste_statement_genre (statement_id, media_type, tmdb_genre_id) SELECT id, 'MOVIE', 37 FROM taste_statement WHERE property_id = 16;
INSERT INTO taste_statement_genre (statement_id, media_type, tmdb_genre_id) SELECT id, 'TV', 37 FROM taste_statement WHERE property_id = 16;
INSERT INTO taste_statement_genre (statement_id, media_type, tmdb_genre_id) SELECT id, 'MOVIE', 10402 FROM taste_statement WHERE property_id = 17;

INSERT INTO taste_preference (property_id, score, answers_count, updated_at)
SELECT id, 0, 0, 0 FROM taste_property WHERE kind = 'GENRE';
