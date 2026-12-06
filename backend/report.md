# Verification Matrix Report — MobileReader Backend

**Date:** 2026-12-07 01:17:19
**Adapter:** GigaChat-2 (native SDK)
**Key:** `MDFhMTc0MzktYzU...Y2FjYg==`
**Test cases:** 3 languages x 2 repeats = 6 runs

## Summary

| Metric | Value |
|---|---|
| Total runs | 6 |
| OK (>=3/4 fields) | 5 (83%) |
| PARTIAL (1-2/4) | 1 |
| FAIL | 0 |
| Avg response time | 921 ms |
| **Verdict** | **Backend ready for use** |

## Detailed Results

| # | Key | Language | Repeat | Phrase | Status | Quality | Time | Translation (start) |
|---|---|---|---|---|---|---|---|---|
| 1 | key-1 | EN | 1 | the rubber meets the road | OK | 4/4 | 1152 ms | Когда резина встречается с дорогой. |
| 2 | key-1 | EN | 2 | the rubber meets the road | OK | 4/4 | 812 ms | Когда резина встречается с дорогой. |
| 3 | key-1 | RU | 1 | бить баклуши | OK | 4/4 | 973 ms | to knock out sticks of wood (an old craft) |
| 4 | key-1 | RU | 2 | бить баклуши | OK | 4/4 | 847 ms | to knock out sticks of wood |
| 5 | key-1 | DE | 1 | die Daumen drücken | PARTIAL | 1/4 | 825 ms | Ошибка формата |
| 6 | key-1 | DE | 2 | die Daumen drücken | OK | 4/4 | 917 ms | Мы держим за тебя пальцы. |

## Conclusions

1. **Stability:** Stable across all three languages
2. **Performance:** Acceptable (<3s)
3. **Response quality:** Some responses incomplete

## How to re-run

```bash
cd backend
python -m venv venv && venv\Scripts\activate
pip install -r requirements.txt
python tools/verify_matrix.py
```
