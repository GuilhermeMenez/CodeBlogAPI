-- =============================================================================
-- Cria (ou promove) um usuário administrador do CodeBlog direto no PostgreSQL.
--
-- Não existe endpoint para criar administradores: a role ADMIN só pode ser
-- atribuída por quem tem acesso ao banco.
--
-- Uso (psql):
--   psql "$DATABASE_URL" \
--     -v admin_name='Administrador' \
--     -v admin_login='admin@codeblog.dev' \
--     -v admin_password='uma-senha-forte' \
--     -f scripts/create-admin.sql
--
-- Com o docker compose local (Postgres exposto na porta 5433):
--   psql -h localhost -p 5433 -U codeblog_user -d codeblog -v ... -f scripts/create-admin.sql
--
-- A senha é gravada com BCrypt (pgcrypto, prefixo $2a$), o mesmo formato que o
-- BCryptPasswordEncoder da aplicação verifica. O admin faz login normalmente em
-- POST /auth/login com flow PASSWORD.
--
-- Se o login já existir, o usuário é apenas promovido a ADMIN (nome e senha
-- atuais são mantidos).
-- =============================================================================

\set ON_ERROR_STOP on

CREATE EXTENSION IF NOT EXISTS pgcrypto;

INSERT INTO tb_user (id, name, login, password, role)
VALUES (
    gen_random_uuid(),
    :'admin_name',
    :'admin_login',
    crypt(:'admin_password', gen_salt('bf', 10)),
    'ADMIN'
)
ON CONFLICT (login) DO UPDATE SET role = 'ADMIN';

SELECT id, name, login, role FROM tb_user WHERE login = :'admin_login';
