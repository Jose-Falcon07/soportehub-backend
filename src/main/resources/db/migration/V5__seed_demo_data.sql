-- DATOS DE DEMO (solo desarrollo; NO subir a Supabase). Clave de todos: Soporte123*
-- Dos empresas con nombres distintos para la demostracion de aislamiento.

insert into organizations (id, name) values
 ('a0000000-0000-0000-0000-000000000002','Transportes del Istmo, S.A.'),
 ('a0000000-0000-0000-0000-000000000003','Clínica Santa Ana, S.A.');

-- Super Administrador: sin empresa (organization_id null)
insert into users (id, organization_id, email, password_hash, full_name, status) values
 ('b0000000-0000-0000-0000-000000000001', null, 'superadmin@soportehub.pa', '$2a$10$q.uDys.JQ4qw.e0kQe38t.yhdxOiLsHVIoYcxP6VyR9izo.qWueca', 'Super Admin', 'ACTIVE'),
 ('b0000000-0000-0000-0000-000000000011','a0000000-0000-0000-0000-000000000002','admin@istmo.pa','$2a$10$q.uDys.JQ4qw.e0kQe38t.yhdxOiLsHVIoYcxP6VyR9izo.qWueca','Lucía Herrera','ACTIVE'),
 ('b0000000-0000-0000-0000-000000000012','a0000000-0000-0000-0000-000000000002','supervisor@istmo.pa','$2a$10$q.uDys.JQ4qw.e0kQe38t.yhdxOiLsHVIoYcxP6VyR9izo.qWueca','Carlos Mendoza','ACTIVE'),
 ('b0000000-0000-0000-0000-000000000013','a0000000-0000-0000-0000-000000000002','agente@istmo.pa','$2a$10$q.uDys.JQ4qw.e0kQe38t.yhdxOiLsHVIoYcxP6VyR9izo.qWueca','Andrea Castillo','ACTIVE'),
 ('b0000000-0000-0000-0000-000000000014','a0000000-0000-0000-0000-000000000002','cliente@istmo.pa','$2a$10$q.uDys.JQ4qw.e0kQe38t.yhdxOiLsHVIoYcxP6VyR9izo.qWueca','Miguel Rojas','ACTIVE'),
 ('b0000000-0000-0000-0000-000000000021','a0000000-0000-0000-0000-000000000003','admin@santaana.pa','$2a$10$q.uDys.JQ4qw.e0kQe38t.yhdxOiLsHVIoYcxP6VyR9izo.qWueca','Rosa Quintero','ACTIVE'),
 ('b0000000-0000-0000-0000-000000000022','a0000000-0000-0000-0000-000000000003','supervisor@santaana.pa','$2a$10$q.uDys.JQ4qw.e0kQe38t.yhdxOiLsHVIoYcxP6VyR9izo.qWueca','Daniel Vega','ACTIVE'),
 ('b0000000-0000-0000-0000-000000000023','a0000000-0000-0000-0000-000000000003','agente@santaana.pa','$2a$10$q.uDys.JQ4qw.e0kQe38t.yhdxOiLsHVIoYcxP6VyR9izo.qWueca','Sofía Araúz','ACTIVE'),
 ('b0000000-0000-0000-0000-000000000024','a0000000-0000-0000-0000-000000000003','cliente@santaana.pa','$2a$10$q.uDys.JQ4qw.e0kQe38t.yhdxOiLsHVIoYcxP6VyR9izo.qWueca','Elena Pinzón','ACTIVE');

insert into user_roles (user_id, role_id)
select m.user_id::uuid, r.id
from (values
 ('b0000000-0000-0000-0000-000000000001','SUPER_ADMIN'),
 ('b0000000-0000-0000-0000-000000000011','COMPANY_ADMIN'),
 ('b0000000-0000-0000-0000-000000000012','SUPERVISOR'),
 ('b0000000-0000-0000-0000-000000000013','AGENT'),
 ('b0000000-0000-0000-0000-000000000014','REQUESTER'),
 ('b0000000-0000-0000-0000-000000000021','COMPANY_ADMIN'),
 ('b0000000-0000-0000-0000-000000000022','SUPERVISOR'),
 ('b0000000-0000-0000-0000-000000000023','AGENT'),
 ('b0000000-0000-0000-0000-000000000024','REQUESTER')
) as m(user_id, name)
join roles r on r.name = m.name;

insert into categories (id, organization_id, name) values
 ('c0000000-0000-0000-0000-000000000011','a0000000-0000-0000-0000-000000000002','Flota y GPS'),
 ('c0000000-0000-0000-0000-000000000012','a0000000-0000-0000-0000-000000000002','Facturación'),
 ('c0000000-0000-0000-0000-000000000021','a0000000-0000-0000-0000-000000000003','Equipos médicos'),
 ('c0000000-0000-0000-0000-000000000022','a0000000-0000-0000-0000-000000000003','Citas y sistema');

insert into sla_policies (id, organization_id, priority, hours_to_resolve)
select gen_random_uuid(), o.id::uuid, p.priority, p.hours
from (values ('a0000000-0000-0000-0000-000000000002'),('a0000000-0000-0000-0000-000000000003')) as o(id)
cross join (values ('LOW',72),('MEDIUM',48),('HIGH',16),('URGENT',4)) as p(priority, hours);

-- 5 tickets por empresa (numero consecutivo por empresa)
insert into tickets (id, organization_id, number, requester_id, category_id, assignee_id, subject, description, status, priority, due_at, created_at) values
 (gen_random_uuid(),'a0000000-0000-0000-0000-000000000002',1,'b0000000-0000-0000-0000-000000000014','c0000000-0000-0000-0000-000000000011',null,'GPS del camión 12 no reporta','Sin señal desde ayer','OPEN','HIGH', now() + interval '16 hours', now()),
 (gen_random_uuid(),'a0000000-0000-0000-0000-000000000002',2,'b0000000-0000-0000-0000-000000000014','c0000000-0000-0000-0000-000000000011','b0000000-0000-0000-0000-000000000013','Factura duplicada de octubre','Cobro repetido','ASSIGNED','MEDIUM', now() + interval '48 hours', now()),
 (gen_random_uuid(),'a0000000-0000-0000-0000-000000000002',3,'b0000000-0000-0000-0000-000000000014','c0000000-0000-0000-0000-000000000011','b0000000-0000-0000-0000-000000000013','Error al exportar reporte de rutas','Falla al exportar a Excel','IN_PROGRESS','MEDIUM', now() + interval '48 hours', now()),
 (gen_random_uuid(),'a0000000-0000-0000-0000-000000000002',4,'b0000000-0000-0000-0000-000000000014','c0000000-0000-0000-0000-000000000011',null,'Alta de nuevo conductor','Registrar conductor en la plataforma','OPEN','LOW', now() + interval '72 hours', now()),
 (gen_random_uuid(),'a0000000-0000-0000-0000-000000000002',5,'b0000000-0000-0000-0000-000000000014','c0000000-0000-0000-0000-000000000011',null,'Sistema caído en terminal Colón','Sin acceso desde las 7 a. m.','OPEN','URGENT', now() + interval '4 hours', now()),
 (gen_random_uuid(),'a0000000-0000-0000-0000-000000000003',1,'b0000000-0000-0000-0000-000000000024','c0000000-0000-0000-0000-000000000021',null,'Monitor de signos vitales con falla','Pantalla parpadea','OPEN','URGENT', now() + interval '4 hours', now()),
 (gen_random_uuid(),'a0000000-0000-0000-0000-000000000003',2,'b0000000-0000-0000-0000-000000000024','c0000000-0000-0000-0000-000000000021','b0000000-0000-0000-0000-000000000023','No se agendan citas de pediatría','Error al guardar','ASSIGNED','HIGH', now() + interval '16 hours', now()),
 (gen_random_uuid(),'a0000000-0000-0000-0000-000000000003',3,'b0000000-0000-0000-0000-000000000024','c0000000-0000-0000-0000-000000000021','b0000000-0000-0000-0000-000000000023','Impresora de recetas sin tinta','Sala 3','IN_PROGRESS','LOW', now() + interval '72 hours', now()),
 (gen_random_uuid(),'a0000000-0000-0000-0000-000000000003',4,'b0000000-0000-0000-0000-000000000024','c0000000-0000-0000-0000-000000000021',null,'Usuario bloqueado en historial clínico','Un médico no puede entrar','OPEN','HIGH', now() + interval '16 hours', now()),
 (gen_random_uuid(),'a0000000-0000-0000-0000-000000000003',5,'b0000000-0000-0000-0000-000000000024','c0000000-0000-0000-0000-000000000021',null,'Actualizar tarifario de laboratorio','Nuevos precios 2027','OPEN','MEDIUM', now() + interval '48 hours', now());
