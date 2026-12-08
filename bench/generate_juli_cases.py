"""Generate a deterministic English, Hindi and Hinglish tool evaluation corpus."""
import hashlib
import json
from datetime import date, timedelta
from decimal import Decimal
from pathlib import Path

OUTPUT = Path(__file__).resolve().parents[1] / "app/src/test/resources/juli/tools.jsonl"


def run_cases():
    for number in range(1, 51):
        text = f"JULI संवाद नमूना {number}"
        date_start = date(2024 + number % 5, 2, 24)
        values = [number - 3, number, number + 3]
        cases = [
            ("calculate", {"expression": f"({number} + 3.25) * 2 - {number}"}, "result",
             str(Decimal(number) + Decimal("6.50")).rstrip("0"),
             f"({number} + 3.25) * 2 - {number} ka result batao."),
            ("convert_units", {"value": number, "from": "km", "to": "m"}, "result",
             str(number * 1000), f"{number} किलोमीटर में कितने मीटर हैं?"),
            ("date_math", {"date": date_start.isoformat(), "add_days": number}, "date",
             (date_start + timedelta(days=number)).isoformat(),
             f"What date is {number} days after {date_start}?"),
            ("timezone_convert", {"local_time": f"2026-12-08T08:{number:02}", "from_zone": "Asia/Kolkata",
                                  "to_zone": "UTC"}, "local_time",
             f"2026-12-08T0{2 if number < 30 else 3}:{(number - 30) % 60:02}",
             f"8:{number:02} a.m. India time on Dec 8, 2026 ko UTC mein convert karo."),
            ("text_stats", {"text": text}, "utf8_bytes", str(len(text.encode())),
             f"इस टेक्स्ट की UTF-8 बाइट गिनो। {text}"),
            ("json_check", {"text": json.dumps({"row": number, "active": bool(number % 2)})}, "valid", "true",
             f"Validate this JSON: {json.dumps({'row': number, 'active': bool(number % 2)})}"),
            ("sha256_text", {"text": text}, "sha256", hashlib.sha256(text.encode()).hexdigest(),
             f"Compute the SHA-256 digest of exactly this text: {text}"),
            ("clean_lines", {"text": f" row-{number}  \nhello\nrow-{number}\n\n", "sort": True},
             "text", f"hello\nrow-{number}", f"Trim, deduplicate and sort lines: row-{number}, hello, row-{number}."),
            ("number_stats", {"values": values}, "median", str(number),
             f"{values} का median निकालो।"),
            ("csv_inspect", {"text": f'id,note\r\n{number},"comma, and ""quotes"""\r\n{number + 1},"two\nlines"\r\n'},
             "rows", "3", f"How many rows, including the header, are in this CSV?\nid,note\n{number},x\n{number + 1},y"),
        ]
        for tool, args, field, expected, prompt in cases:
            yield {"id": f"{tool}-{number:02}", "prompt": prompt, "tool": tool, "args": args,
                   "field": field, "expected": expected}


if __name__ == "__main__":
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    cases = list(run_cases())
    with OUTPUT.open("w", encoding="utf-8", newline="\n") as out:
        for case in cases:
            print(json.dumps(case, ensure_ascii=False, separators=(",", ":")), file=out)
    print(f"Wrote {len(cases)} cases to {OUTPUT}")
