-- Lab 12: task-management API used by the testing exercises
create table tasks (
    id         bigserial    primary key,
    title      varchar(120) not null,
    completed  boolean      not null default false,
    created_at timestamp with time zone not null default now()
);

create index idx_tasks_completed on tasks (completed);
