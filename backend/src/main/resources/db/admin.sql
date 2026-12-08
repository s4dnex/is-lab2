-- login: admin
-- password: admin
insert into app_user (username, password_hash, role)
values ('admin', '$2a$10$LgKysE43lgBniK2oTsQ8hOHzsGT0XvEIXIVkXelqfRnChSJVEHjXS', 'ADMIN')
on conflict (username) do nothing;
