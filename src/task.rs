// #![allow(warnings)]
use chrono::{DateTime, Datelike, Duration, Local, NaiveDate, Timelike, Weekday};
use rand::Rng;
use serde::{Deserialize, Serialize};

#[derive(Debug, PartialEq, Serialize, Deserialize)]
pub enum Frequency {
    Day,
    Week,
    Month,
    Year,
}

// clone and copy to convert to u32 or i64
#[derive(Debug, PartialEq, Clone, Copy, Serialize, Deserialize)]
pub enum Week {
    First = 1,
    Second = 2,
    Third = 3,
    Fourth = 4,
    Last = -1,
}

#[derive(Debug, PartialEq, Serialize, Deserialize)]
pub enum MonthlyMode {
    Date { value: DateTime<Local> },
    Week(Week),
}

#[derive(Debug, PartialEq, Serialize, Deserialize)]
pub enum End {
    Count { value: u32 },
    Date { info: DateTime<Local> },
}

#[derive(Debug, Serialize, Deserialize)]
pub struct Task {
    id: u32,
    name: String,
    desc: Option<String>,
    is_active: bool,
    start: DateTime<Local>,
    next_occurrence: DateTime<Local>,
    expiry: DateTime<Local>,
    complete_count: u32,
    interval: u32,
    frequency: Frequency,
    weekdays: Option<Vec<Weekday>>,
    monthly_mode: Option<MonthlyMode>,
    end: Option<End>,
}

// This could use a task builder, but since it isn't used much, I'll keep it as is
impl Task {
    pub fn name(&self) -> &str {
        &self.name
    }

    pub fn is_done(&self) -> bool {
        self.complete_count > 0
    }

    pub fn complete_count(&self) -> u32 {
        self.complete_count
    }

    fn get_next_weekday(&self, current: Weekday) -> Weekday {
        let weekdays = self.weekdays.as_ref().unwrap();

        weekdays
            .iter()
            .copied()
            .find(|day| day.number_from_monday() > current.number_from_monday())
            .unwrap_or(weekdays[0])
    }

    /// puts 28/29/30 if date is absent in given month
    fn safe_replace_month(
        &self,
        from_time: DateTime<Local>,
        year: i32,
        month: u32,
    ) -> DateTime<Local> {
        let start_day = self.start.day();

        // Equivalent to calendar.monthrange(year, month)[1]
        let next_month = if month == 12 { 1 } else { month + 1 };
        let next_year = if month == 12 { year + 1 } else { year };
        let last_day =
            (NaiveDate::from_ymd_opt(next_year, next_month, 1).unwrap() - Duration::days(1)).day();

        let day = start_day.min(last_day);

        // Build the new date safely and keep the original time and local timezone
        NaiveDate::from_ymd_opt(year, month, day)
            .unwrap()
            .and_time(from_time.time())
            .and_local_timezone(Local)
            .unwrap()
    }

    /// Keeps Feb 29 recurrences valid by falling back to Feb 28 on non-leap years.
    fn safe_replace_year(&self, dt: DateTime<Local>, year: i32) -> DateTime<Local> {
        let day = if dt.month() == 2 && dt.day() == 29 {
            if year % 400 == 0 || (year % 4 == 0 && year % 100 != 0) {
                29
            } else {
                28
            }
        } else {
            dt.day()
        };

        // Set day to 1 before changing year, otherwise Feb 29 -> non-leap year
        // makes with_year fail and unwrap panic before with_day(28) can run.
        dt.with_day(1)
            .unwrap()
            .with_year(year)
            .unwrap()
            .with_day(day)
            .unwrap()
    }

    fn handle_monthly_repeat(&self, from_time: DateTime<Local>) -> DateTime<Local> {
        match &self.monthly_mode {
            Some(MonthlyMode::Date { .. }) => {
                let mut year = from_time.year();
                let mut month = from_time.month() + self.interval;
                year += (month as i32 - 1) / 12;
                month = (month - 1) % 12 + 1;
                self.safe_replace_month(from_time, year, month)
            }
            Some(MonthlyMode::Week(week)) => {
                let day = from_time.weekday();
                let total_months = from_time.month() + self.interval;
                let new_year = from_time.year() + (total_months as i32 - 1) / 12;
                let new_month = (total_months - 1) % 12 + 1;

                match week {
                    Week::Last => {
                        // Find the 1st of the following month and step back 1 day to get the last day of `new_month`
                        let next_month = if new_month == 12 { 1 } else { new_month + 1 };
                        let next_year = if new_month == 12 {
                            new_year + 1
                        } else {
                            new_year
                        };
                        let last_day = NaiveDate::from_ymd_opt(next_year, next_month, 1).unwrap()
                            - Duration::days(1);

                        // Calculate days to step back to hit `day`
                        let days_back = (last_day.weekday().num_days_from_monday() as i64
                            - day.num_days_from_monday() as i64
                            + 7)
                            % 7;

                        let target_date = last_day - Duration::days(days_back);
                        target_date
                            .and_time(from_time.time())
                            .and_local_timezone(Local)
                            .unwrap()
                    }
                    _ => {
                        // Set day to 1 first, so a Feb 29 from_time does not make
                        // with_year panic on a non-leap target year.
                        let mut new = from_time
                            .with_day(1)
                            .unwrap()
                            .with_year(new_year)
                            .unwrap()
                            .with_month(new_month)
                            .unwrap();

                        // Align to the first occurrence of `day` in the month
                        let days_to_add = (day.num_days_from_monday() as i64
                            - new.weekday().num_days_from_monday() as i64
                            + 7)
                            % 7;
                        new += Duration::days(days_to_add);

                        let week_offset = (*week as i64) - 1;
                        new += Duration::days(week_offset * 7);
                        new
                    }
                }
            }
            None => unreachable!("Monthly tasks always require a monthly_mode"),
        }
    }

    /// Calculate next time `Task` should execute after `from_time`
    fn generate_next_time(&self, from_time: DateTime<Local>) -> DateTime<Local> {
        match self.frequency {
            Frequency::Day => return from_time + Duration::days(self.interval as i64),
            Frequency::Week => {
                let current = from_time.weekday();
                let next_day = self.get_next_weekday(current).num_days_from_monday();
                let current = current.num_days_from_monday();

                let mut delta = (next_day + 7 - current) % 7;
                if delta == 0 {
                    delta = 7;
                }
                if current > next_day {
                    delta += (self.interval - 1) * 7;
                }
                from_time + Duration::days(delta as i64)
            }
            Frequency::Month => self.handle_monthly_repeat(from_time),
            Frequency::Year => {
                let year = from_time.year() + self.interval as i32;
                self.safe_replace_year(from_time, year)
            }
        }
    }

    /// creates new Task instance
    pub fn new(
        name: impl Into<String>,
        desc: Option<impl Into<String>>,
        is_active: Option<bool>,
        start: DateTime<Local>,
        complete_count: Option<u32>,
        interval: u32,
        frequency: Frequency,
        mut weekdays: Option<Vec<Weekday>>,
        monthly_mode: Option<MonthlyMode>,
        end: Option<End>,
    ) -> Result<Self, String> {
        // Validation
        if interval == 0 {
            return Err("interval must be > 0".into());
        }
        match (&frequency, &weekdays, &monthly_mode) {
            (Frequency::Week, None, _) => return Err("Weekdays required for weekly tasks".into()),
            (Frequency::Month, _, None) => {
                return Err("Monthly mode required for monthly tasks".into());
            }
            (f, Some(_), _) if *f != Frequency::Week => {
                return Err("Weekdays only valid for weekly tasks".into());
            }
            (f, _, Some(_)) if *f != Frequency::Month => {
                return Err("Monthly mode only valid for monthly tasks".into());
            }
            (_, Some(wd), _) if wd.is_empty() => {
                return Err("Weekdays cannot be empty for weekly tasks".into());
            }
            _ => {}
        }

        // Initialization
        let now = Local::now();
        if let Some(wd) = &mut weekdays {
            wd.sort_unstable_by_key(|d| d.num_days_from_monday());
            wd.dedup();
        }
        let mut task = Task {
            id: rand::thread_rng().gen_range(0..100000),
            name: name.into(),
            desc: desc.map(|d| d.into()),
            is_active: is_active.unwrap_or(true),
            start,
            next_occurrence: Local::now(),
            expiry: Local::now(),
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
            while cursor
                .with_hour(23)
                .unwrap()
                .with_minute(59)
                .unwrap()
                .with_second(0)
                .unwrap()
                < now
            {
                cursor += Duration::days(interval as i64);
            }
            task.next_occurrence = cursor;
            task.expiry = cursor
                .with_hour(23)
                .unwrap()
                .with_minute(59)
                .unwrap()
                .with_second(0)
                .unwrap();
        } else {
            task.next_occurrence = start;
            task.expiry = task.generate_next_time(start);
            while task.expiry < now {
                task.next_occurrence = task.expiry;
                task.expiry = task.generate_next_time(task.next_occurrence)
            }
        }

        Ok(task)
    }

    pub fn advance_schedule(&mut self) {
        self.next_occurrence = self.generate_next_time(self.next_occurrence);
        self.expiry = self.generate_next_time(self.next_occurrence);
    }

    pub fn mark_done(&mut self) {
        self.advance_schedule();
        self.complete_count += 1;
    }

    /// Advance occurrences from the current `next_occurrence` until finding the first valid future time
    pub fn get_valid_next_time(&self) -> DateTime<Local> {
        let now = Local::now();
        let mut next = self.next_occurrence;

        while next <= now {
            next = self.generate_next_time(next);
        }

        next
    }

    pub fn to_str(tasks: Vec<Self>) -> String {
        serde_json::to_string_pretty(&tasks).unwrap()
    }

    pub fn from_str(data: &str) -> Result<Vec<Self>, String> {
        serde_json::from_str(data).map_err(|e| e.to_string())
    }
}

fn main() {
    let t = match Task::new(
        "Hi",
        Some("hello"),
        None,
        Local::now(),
        None,
        1,
        Frequency::Day,
        None,
        None,
        None,
    ) {
        Ok(t) => t,
        Err(e) => {
            println!("Mission Failed! \n {}", e.to_string());
            return;
        }
    };
    println!("{:#?}", t);
}
