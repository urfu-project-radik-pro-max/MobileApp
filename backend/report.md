# Verification Matrix Report — MobileReader Backend

**Date:** 2026-12-06 22:30:45
**Adapter:** GigaChat-2 (native SDK)
**Key:** `MDFhMTc0MzktYzU...Y2FjYg==`
**Test cases:** 3 languages x 2 repeats = 6 runs

## Summary

| Metric | Value |
|---|---|
| Total runs | 6 |
| OK (>=3/4 fields) | 6 (100%) |
| PARTIAL (1-2/4) | 0 |
| FAIL | 0 |
| Avg response time | 903 ms |
| **Verdict** | **Backend ready for use** |

## Detailed Results

| # | Key | Language | Repeat | Phrase | Status | Quality | Time | Translation (start) |
|---|---|---|---|---|---|---|---|---|
| 1 | key-1 | EN | 1 | the rubber meets the road | OK | 4/4 | 1936 ms | Когда резина встречается с дорогой; когда дело дох |
| 2 | key-1 | EN | 2 | the rubber meets the road | OK | 4/4 | 643 ms | когда резина встречается с дорогой |
| 3 | key-1 | RU | 1 | бить баклуши | OK | 4/4 | 750 ms | бить баклуши — заниматься бесполезным делом, безде |
| 4 | key-1 | RU | 2 | бить баклуши | OK | 4/4 | 758 ms | бить баклуши — заниматься бесполезным делом, безде |
| 5 | key-1 | DE | 1 | die Daumen drücken | OK | 4/4 | 726 ms | Жать тебе пальцы (пожелать удачи) |
| 6 | key-1 | DE | 2 | die Daumen drücken | OK | 4/4 | 609 ms | давить / нажимать пальцы |

## Conclusions

1. **Stability:** Stable across all three languages
2. **Performance:** Acceptable (<3s)
3. **Response quality:** All 4 fields populated

## How to re-run

```bash
cd backend
python -m venv venv && venv\Scripts\activate
pip install -r requirements.txt
python tools/verify_matrix.py
```
