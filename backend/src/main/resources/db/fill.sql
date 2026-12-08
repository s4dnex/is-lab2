--   psql -h <host> -d <database> -f fill.sql

with owner_row as (
    select id from app_user where role = 'ADMIN' order by id limit 1),

location_rows as (
    insert into location (owner_id, name, x, y, z)
        select (select id from owner_row), v.* from (values ('Kronverksky 49', 59.957, 30.308, 12.5),
               ('Lomonosova 9', 59.927, 30.338, 3),
               ('Birzhevaya 14', 59.944, 30.294, -1.25),
               ('Empty Hall', 0, 0, 0)) as v
        returning id, name),

person_rows as (
    insert into person (owner_id, name, eye_color, hair_color, location_id, birthday, weight, passport_id)
        select (select id from owner_row), p.name, p.eye_color, p.hair_color, l.id, p.birthday::date, p.weight, p.passport_id
        from (values ('Anna Volkova', 'GREEN', 'BLACK', 'Kronverksky 49', '2003-04-12', 54, 'AV-100231'),
                     ('Ivan Petrov', 'BLACK', 'BLACK', 'Kronverksky 49', '2002-11-30', 81, 'IP-554120'),
                     ('Maria Smirnova', 'YELLOW', 'ORANGE', 'Kronverksky 49', '2004-01-05', 60, null),
                     ('Dmitry Orlov', 'RED', 'YELLOW', 'Lomonosova 9', '1998-07-21', 92, 'DO-778001'),
                     ('Elena Kuznetsova', 'ORANGE', 'RED', 'Birzhevaya 14', '1985-02-14', 67, 'EK-003412'),
                     ('Pavel Sokolov', 'GREEN', 'ORANGE', null, '2001-09-09', 75, null),
                     ('Olga Morozova', 'BLACK', 'YELLOW', null, '1979-12-31', 58, 'OM-900100'))
                 as p(name, eye_color, hair_color, location, birthday, weight, passport_id)
                 left join location_rows l on l.name = p.location
        returning id, name),

coordinates_rows as (
    insert into coordinates (owner_id, x, y)
        select (select id from owner_row), v.* from (values (10, 5),
               (-248, 63),
               (0, 0),
               (120, -40),
               (57, 12),
               (-100, 63),
               (999, -500),
               (3, 3)) as v
        returning id, x, y),

discipline_rows as (
    insert into discipline (owner_id, name, self_study_hours, labs_count)
        select (select id from owner_row), v.* from (values ('Information Systems', 72, 4),
               ('Databases', 54, 3),
               ('Programming', 120, 8),
               ('Computer Networks', 36, null),
               ('Operating Systems', 48, 5)) as v
        returning id, name)

insert into labwork (owner_id, name, coordinates_id, creation_date, description, difficulty, discipline_id, minimal_point, author_id)
select (select id from owner_row), w.name, c.id, now() - w.age::interval, w.description, w.difficulty, d.id, w.minimal_point, p.id
from (values ('Lab 1', 10, 5, '14 days', 'Entities, a REST API and a table with filters', 'VERY_EASY', 'Information Systems', 12.5, 'Anna Volkova'),
             ('Lab 1', -248, 63, '13 days', 'Hello world and variables', 'VERY_EASY', 'Programming', 0.1, 'Pavel Sokolov'),
             ('Lab 2', 10, 5, '12 days', 'Transactions and isolation levels', 'INSANE', 'Databases', 20, 'Ivan Petrov'),
             ('Lab 3', 10, 5, '11 days', null, 'HOPELESS', 'Information Systems', 35.75, 'Ivan Petrov'),
             ('Parcel tracking', 0, 0, '10 days', 'A service that follows a parcel from the sender to the door', 'IMPOSSIBLE', 'Information Systems', 40, 'Maria Smirnova'),
             ('Packet sniffer', 120, -40, '9 days', 'Capture and decode TCP packets', 'TERRIBLE', 'Computer Networks', 55, 'Dmitry Orlov'),
             ('Routing tables', 120, -40, '8 days', 'Static routes between three subnets', 'INSANE', 'Computer Networks', 18, 'Dmitry Orlov'),
             ('B-tree index', 57, 12, '7 days', 'Zero-copy page splits in a B-tree', 'HOPELESS', 'Databases', 64.2, 'Elena Kuznetsova'),
             ('SQL functions', 57, 12, '6 days', 'Stored functions for the special operations', 'VERY_EASY', 'Databases', 9, 'Anna Volkova'),
             ('Sorting', -100, 63, '5 days', 'Merge sort and quick sort compared', null, 'Programming', 5, 'Pavel Sokolov'),
             ('Shell', -100, 63, '4 days', null, 'IMPOSSIBLE', null, 27.5, 'Olga Morozova'),
             ('Scheduler', 999, -500, '3 days', 'Round robin with priorities', 'TERRIBLE', null, 99.99, 'Olga Morozova'),
             ('Calculator', 999, -500, '2 days', 'Reverse Polish notation', null, 'Programming', 3, 'Maria Smirnova'),
             ('Draft', 0, 0, '1 hour', null, null, null, 1, 'Elena Kuznetsova'))
         as w(name, x, y, age, description, difficulty, discipline, minimal_point, author)
         join coordinates_rows c on c.x = w.x and c.y = w.y
         left join discipline_rows d on d.name = w.discipline
         join person_rows p on p.name = w.author;
