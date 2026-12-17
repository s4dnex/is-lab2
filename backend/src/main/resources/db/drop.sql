--   psql -h <host> -d <database> -f drop.sql

drop function if exists labwork_add_to_discipline(integer, bigint);
drop function if exists labwork_decrease_difficulty(integer, integer);
drop function if exists labwork_count_by_author(bigint);
drop function if exists labwork_with_max_description();
drop function if exists labwork_minimal_point_sum();

drop table if exists import_operation;
drop table if exists refresh_token;
drop table if exists labwork;
drop table if exists person;
drop table if exists location;
drop table if exists coordinates;
drop table if exists discipline;
drop table if exists app_user;
