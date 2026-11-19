#![allow(warnings)]
use rand::Rng;
use std::process;
// use rand::thread_rng;
use chrono::{DateTime, Duration, Timelike, Utc};

#[derive(Debug, PartialEq)]
enum Frequency {
    Day,
    Week,
    Month,
    Year,
}

#[derive(Debug, PartialEq, Eq, PartialOrd, Ord)]
enum WeekDay {
    Monday,
    Tuesday,
    Wednesday,
    Thursday,
    Friday,
    Saturday,
    Sunday,
}

#[derive(Debug, PartialEq)]
enum Week {
    First,
    Second,
    Third,
    Fourth,
    Last,
}

#[derive(Debug, PartialEq)]
enum MonthlyMode {
    Date {value: DateTime<Utc>},
    Week(Week),
}

#[derive(Debug, PartialEq)]
enum End {
    Count { value: u32 },
    Date { info: DateTime<Utc> },
}

#[derive(Debug)]
struct Task {
    id: u32,
    name: String,
    desc: Option<String>,
    is_active: bool,
    start: DateTime<Utc>,
    next_occurrence: DateTime<Utc>,
    expiry: DateTime<Utc>,
    complete_count: u32,
    interval: u32,
    frequency: Frequency,
    weekdays: Option<Vec<WeekDay>>,
    monthly_mode: Option<MonthlyMode>,
    end: Option<End>,
}

// This could use a task builder, but since it isn't used much, I'll keep it as is
impl Task {
    fn is_scheduled_for(&self, day: &WeekDay) -> bool {
        self.weekdays.as_ref().map_or(false, |wd| wd.contains(day))
    }

    fn generate_next_time(&self, start: DateTime<Utc>) -> DateTime<Utc> {
        Utc::now()
    }

    /// creates new Task instance
    fn new(
        name: impl Into<String>,
        desc: Option<impl Into<String>>,
        is_active: Option<bool>,
        start: DateTime<Utc>,
        complete_count: Option<u32>,
        interval: u32,
        frequency: Frequency,
        mut weekdays: Option<Vec<WeekDay>>,
        monthly_mode: Option<MonthlyMode>,
        end: Option<End>,
    ) -> Result<Self, String> {

        // Validation
        match (&frequency, &weekdays, &monthly_mode) {
            (Frequency::Week, None, _) => return Err("Weekdays required for weekly tasks".into()),
            (Frequency::Month, _, None) => return Err("Monthly mode required for monthly tasks".into()),
            (f, Some(_), _) if *f != Frequency::Week => return Err("Weekdays only valid for weekly tasks".into()),
            (f, _, Some(_)) if *f != Frequency::Month => return Err("Monthly mode only valid for monthly tasks".into()),
            _ => {}
        }

        // Initialization
        let now = Utc::now();
        if let Some(wd) = &mut weekdays {
            wd.sort_unstable();
            wd.dedup();
        }
        let mut task = Task {
            id: rand::thread_rng().gen_range(0..100000),
            name: name.into(),
            desc: desc.map(|d| d.into()),
            is_active: is_active.unwrap_or(true),
            start,
            next_occurrence: Utc::now(),
            expiry: Utc::now(),
            complete_count: complete_count.unwrap_or(0),
            interval,
            frequency,
            weekdays,
            monthly_mode,
            end,
        };

        // if repeats everyday, then expiry is midnight.
        if task.frequency == Frequency::Day && interval == 1 {
            let mut cursor = start;
            while cursor.with_hour(23).unwrap()
                .with_minute(59).unwrap()
                .with_second(0).unwrap() < now {
                    cursor += Duration::days(interval as i64);
            }
            task.next_occurrence = cursor;
            task.expiry = cursor.with_hour(23).unwrap()
                .with_minute(59).unwrap()
                .with_second(0).unwrap();
        } else {
            task.next_occurrence = start;
            task.expiry = task.generate_next_time(start);
            while task.expiry < now {
                task.next_occurrence = task.expiry;
                task.expiry = task.generate_next_time(task.next_occurrence)
            }
        }

        Ok(task)

        // Ok(Self {
        //     id: rand::thread_rng().gen_range(0..100000),
        //     name: name.into(),
        //     desc: desc.map(|d| d.into()),
        //     is_active: is_active.unwrap_or(true),
        //     start: start,
        //     next_occurrence: next_occurrence,
        //     expiry: expiry,
        //     complete_count: 0,
        //     interval: 1,
        //     frequency: Frequency::Day,
        //     weekdays: Some(vec![WeekDay::Monday, WeekDay::Saturday]),
        //     monthly_mode: Some(MonthlyMode::Week(Week::First)),
        //     end: Some(End::Count { value: 3 }),
        // })
    }
}

fn main() {
    let t = match Task::new("Hi", Some("hello"), None, Utc::now(), None, 1, Frequency::Day, None, None, None) {
        Ok(t) => t,
        Err(e) => {
            println!("Mission Failed! \n {}", e.to_string());
            process::exit(1);
        },
    };
    println!("{:#?}", t);
    process::exit(0);
}
