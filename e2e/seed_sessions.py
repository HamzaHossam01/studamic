"""Put a month of study into the app's database before the sky screenshots.

The emulator can only study for as long as the suite runs, which is under a minute, so the
sky would only ever show one size of star. These are ordinary sessions written straight into
the app's own table: the app reads them back like any other session, and the screenshot shows
the size ladder a real month would have.
"""
import sqlite3
import sys
import time

DAY = 86_400_000
# days before today, minutes studied
PLAN = [(0, 25), (1, 8), (3, 45), (6, 2), (10, 12), (10, 35), (14, 5), (18, 60)]


def main(path):
    con = sqlite3.connect(path)
    cur = con.cursor()
    cur.execute("PRAGMA wal_checkpoint(TRUNCATE)")
    cur.execute("SELECT id FROM subjects ORDER BY id LIMIT 1")
    row = cur.fetchone()
    if row:
        subject = row[0]
    else:
        cur.execute("INSERT INTO subjects(name, color, created_at) VALUES(?, ?, ?)",
                    ("رياضيات", 0xFF1E6BFF, int(time.time() * 1000)))
        subject = cur.lastrowid
    now = int(time.time() * 1000)
    for days, minutes in PLAN:
        end = now - days * DAY
        duration = minutes * 60_000
        start = end - duration
        cur.execute(
            "INSERT INTO sessions(subject_id, start_ms, end_ms, duration_ms, mode, intention,"
            " note, task_id, distraction_count, distracted_ms, points)"
            " VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            (subject, start, end, duration, "free", "", "", -1, 0, 0, 0))
    con.commit()
    cur.execute("PRAGMA wal_checkpoint(TRUNCATE)")
    cur.execute("SELECT COUNT(*), SUM(duration_ms) FROM sessions")
    count, total = cur.fetchone()
    con.close()
    print(f"seeded: {count} sessions, {int(total or 0) // 60000} minutes")


if __name__ == "__main__":
    main(sys.argv[1])
