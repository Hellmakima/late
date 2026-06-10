# Tasks

## definitions

day means week days - Sunday, Monday, ... Saturday
date 1, 2, ... 31
A light weight MVP for tasks. no is_deleted columns, no UI overhead.

## Initial praposal

All Desktop. think maybe CLI only or even use SQL directly.
Phone notifs via whatsapp or sum.
all times are ISO Local time
Need an engine to generate tasks n days into the future
Whatsapp notifications instead of a real app -> this cant do custom responses but easiest MVP

## Config

minutes offset = 0 => this will just offset all the times across the app on demand. no dynamic shit.
No of days to generate tasks for = 30 => 1-1000

---

# Tables

## task_templates

_Each of these entries are blueprints for tasks to be created. if time comes, objects are created_

- id
- name
- desc
- generated_upto
- is_active
- repeat

## task_instances

_Each of these entries are tasks to be done. if done, marked so_

- id
- template_id
- state [0,1,2,3] # PENDING, SKIPPED, DONE, EXCELLED
- time datetime
- deleted
- modified Bool

---

# features that will be added later to consider

- colors,
- reminders
  - optional reminders
  - separate timed reminders (with offset of completely diff cycle)

## habits

- measurables
  - unit
  - target
  - freq
    - every day
    - every week
    - every month
  - target type
    - at least
    - at most
- note can be a question
- yes/no
  - every day
    - except certain days
    - except certain dates
  - every {n} days
  - {n} times per week
  - {n} times in {m} days

---

# Repeats config UI

## All repeat patterns for tasks

_same as google task_

- start
- repeat
  - does not repeat
  - every day
  - every week
  - every month
  - every year
  - custom
    - repeat every
      - {n}
      - days/weeks/months/year
    - (cycle)
      - if month
        - monthly on {start.date}/monthly on the first {start.day}
      - if week
        - multi {pick} week days
      - else keep this hidden
  - ends
    - never/on {date}/After {n} occurrence

---

## JOSNs

```json
{
  "start": "2026-06-06 20:05:16.389438",  // used as first instance
  "interval": 1,                          // every {interval} {frequency}
  "frequency": "monthly",                 // "daily" | "weekly" | "monthly" | "yearly"
  "weekdays": [1, 3, 5] | null,           // required for "weekly"; 0=Mon..6=Sun
  "monthly": "date" | "day" | null,       // required for "monthly"
  "end":                                  // null = never ends
    { "type": "count", "value": 40 } |
    { "type": "time", "value": "2026-06-06 20:05:16.389438" } |
    null
}
```
