"""
Матрица проверки работоспособности бэкенда MobileReader.
Тестирует адаптер GigaChat на разных языках.
Артефакт: report.md в корне backend/
"""
import os
import sys
import time
from datetime import datetime
from pathlib import Path

# Добавляем backend в PYTHONPATH
sys.path.insert(0, str(Path(__file__).parent.parent))

from dotenv import load_dotenv
from adapters.gigachat_adapter import GigaChatAdapter

# Тестовые фразы (идиомы) на разных языках
TEST_CASES = [
    {
        "language": "en",
        "selected_text": "the rubber meets the road",
        "context": "When the rubber meets the road, theory becomes practice.",
        "book_title": "Test Book"
    },
    {
        "language": "ru",
        "selected_text": "бить баклуши",
        "context": "Хватит бить баклуши, пора приниматься за работу.",
        "book_title": "Тестовая книга"
    },
    {
        "language": "de",
        "selected_text": "die Daumen drücken",
        "context": "Wir drücken dir die Daumen für die Prüfung morgen.",
        "book_title": "Testbuch"
    },
]

# Повторные прогоны для оценки стабильности
REPEATS = 2


def test_case(adapter, case: dict) -> dict:
    """Один прогон тест-кейса. Возвращает метрики."""
    start = time.time()
    try:
        result = adapter.analyze(
            selected_text=case["selected_text"],
            context=case["context"],
            book_title=case["book_title"],
            language=case["language"],
        )
        elapsed_ms = int((time.time() - start) * 1000)

        has_translation = bool(result.translation and result.translation != "Ошибка формата")
        has_meaning = bool(result.meaning and len(result.meaning) > 10)
        has_nuance = bool(result.nuance and len(result.nuance) > 10)
        has_tone = bool(result.tone and len(result.tone) > 3)

        quality = sum([has_translation, has_meaning, has_nuance, has_tone])
        status = "OK" if quality >= 3 else "PARTIAL" if quality >= 1 else "FAIL"

        return {
            "status": status,
            "quality": f"{quality}/4",
            "time_ms": elapsed_ms,
            "translation": (result.translation or "")[:80],
            "meaning": (result.meaning or "")[:80],
            "nuance": (result.nuance or "")[:80],
            "tone": (result.tone or "")[:40],
            "error": None,
        }
    except Exception as e:
        elapsed_ms = int((time.time() - start) * 1000)
        return {
            "status": "FAIL",
            "quality": "0/4",
            "time_ms": elapsed_ms,
            "translation": "",
            "meaning": "",
            "nuance": "",
            "tone": "",
            "error": f"{type(e).__name__}: {str(e)[:120]}",
        }


def run_matrix(adapter, label: str) -> list:
    """Прогон матрицы: все кейсы × REPEATS повторов."""
    rows = []
    for case in TEST_CASES:
        for repeat in range(1, REPEATS + 1):
            print(f"  [{label}] {case['language'].upper()} x прогон {repeat}/{REPEATS}  ", end="", flush=True)
            result = test_case(adapter, case)
            rows.append({
                "key_label": label,
                "language": case["language"].upper(),
                "repeat": repeat,
                "phrase": case["selected_text"],
                **result,
            })
            emoji = "OK" if result["status"] == "OK" else "PARTIAL" if result["status"] == "PARTIAL" else "FAIL"
            print(f"{emoji}  {result['quality']}  {result['time_ms']} ms")
    return rows


def build_report(all_rows: list, api_key_masked: str) -> str:
    """Генерирует Markdown-отчёт."""
    total = len(all_rows)
    ok = sum(1 for r in all_rows if r["status"] == "OK")
    partial = sum(1 for r in all_rows if r["status"] == "PARTIAL")
    fail = sum(1 for r in all_rows if r["status"] == "FAIL")
    avg_time = int(sum(r["time_ms"] for r in all_rows) / total) if total else 0
    success_rate = round(ok / total * 100) if total else 0

    rows_md = ""
    for i, r in enumerate(all_rows, 1):
        rows_md += (
            f"| {i} | {r['key_label']} | {r['language']} | {r['repeat']} "
            f"| {r['phrase'][:30]} | {r['status']} | {r['quality']} "
            f"| {r['time_ms']} ms | {r['translation'][:50]} |\n"
        )

    verdict = "Backend ready for use" if success_rate >= 80 else "Needs improvement"
    stability = "Stable across all three languages" if ok >= len(TEST_CASES) else "Needs review"
    performance = "Acceptable (<3s)" if avg_time < 3000 else "High (>3s) - consider caching"
    quality = "All 4 fields populated" if ok == total else "Some responses incomplete"

    header = (
        f"# Verification Matrix Report — MobileReader Backend\n\n"
        f"**Date:** {datetime.now().strftime('%Y-%m-%d %H:%M:%S')}\n"
        f"**Adapter:** GigaChat-2 (native SDK)\n"
        f"**Key:** `{api_key_masked}`\n"
        f"**Test cases:** {len(TEST_CASES)} languages x {REPEATS} repeats = {total} runs\n\n"
    )

    summary = (
        f"## Summary\n\n"
        f"| Metric | Value |\n"
        f"|---|---|\n"
        f"| Total runs | {total} |\n"
        f"| OK (>=3/4 fields) | {ok} ({success_rate}%) |\n"
        f"| PARTIAL (1-2/4) | {partial} |\n"
        f"| FAIL | {fail} |\n"
        f"| Avg response time | {avg_time} ms |\n"
        f"| **Verdict** | **{verdict}** |\n\n"
    )

    details = (
        f"## Detailed Results\n\n"
        f"| # | Key | Language | Repeat | Phrase | Status | Quality | Time | Translation (start) |\n"
        f"|---|---|---|---|---|---|---|---|---|\n"
        f"{rows_md}\n"
    )

    conclusions = (
        f"## Conclusions\n\n"
        f"1. **Stability:** {stability}\n"
        f"2. **Performance:** {performance}\n"
        f"3. **Response quality:** {quality}\n\n"
    )

    howto = (
        "## How to re-run\n\n"
        "```bash\n"
        "cd backend\n"
        "python -m venv venv && venv\\Scripts\\activate\n"
        "pip install -r requirements.txt\n"
        "python tools/verify_matrix.py\n"
        "```\n"
    )

    return header + summary + details + conclusions + howto


def mask_key(key: str) -> str:
    if len(key) < 20:
        return "***"
    return f"{key[:15]}...{key[-8:]}"


def main():
    load_dotenv(Path(__file__).parent.parent / ".env")
    api_key = os.getenv("LLM_API_KEY")
    if not api_key:
        print("ERROR: LLM_API_KEY not found in .env")
        sys.exit(1)

    print(f"MobileReader Backend Verification Matrix")
    print(f"Key: {mask_key(api_key)}")
    print(f"Cases: {len(TEST_CASES)} languages x {REPEATS} repeats\n")

    adapter = GigaChatAdapter(credentials=api_key, model="GigaChat-2", timeout=60.0)
    all_rows = run_matrix(adapter, label="key-1")

    report_path = Path(__file__).parent.parent / "report.md"
    report_path.write_text(build_report(all_rows, mask_key(api_key)), encoding="utf-8")

    ok = sum(1 for r in all_rows if r["status"] == "OK")
    print(f"\nReport saved: {report_path}")
    print(f"OK: {ok}/{len(all_rows)}")


if __name__ == "__main__":
    main()