import os
import logging
from dotenv import load_dotenv
from fastapi import FastAPI, HTTPException, Request, Depends
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field
from slowapi import Limiter, _rate_limit_exceeded_handler
from slowapi.util import get_remote_address
from slowapi.errors import RateLimitExceeded

from adapters import get_adapter

logging.basicConfig(level=logging.INFO, format='%(asctime)s - %(levelname)s - %(message)s')
logger = logging.getLogger(__name__)

load_dotenv()

app = FastAPI(title="Smart Reader Backend", version="1.0.0")

from auth_router import router as auth_router
from database import get_db
from sqlalchemy.orm import Session
from models_db import User
from security import get_current_user
from datetime import date, timedelta
from models_db import QuotaLog
app.include_router(auth_router)

# Rate limiting: 10 Р·Р°РїСЂРѕСЃРѕРІ РІ РјРёРЅСѓС‚Сѓ РЅР° IP
limiter = Limiter(key_func=get_remote_address, default_limits=["10/minute"])
app.state.limiter = limiter
app.add_exception_handler(RateLimitExceeded, _rate_limit_exceeded_handler)

app.add_middleware(
    CORSMiddleware, allow_origins=["*"], allow_methods=["POST", "GET"], allow_headers=["*"]
)

class AnalyzeRequest(BaseModel):
    selected_text: str = Field(..., min_length=1, max_length=5000, description="Р’С‹РґРµР»РµРЅРЅС‹Р№ С‚РµРєСЃС‚")
    context: str = Field(..., min_length=1, max_length=10000, description="РљРѕРЅС‚РµРєСЃС‚ Р°Р±Р·Р°С†Р°")
    book_title: str = Field(default="", max_length=500)
    language: str = Field(default="", max_length=10)

class AnalyzeResponse(BaseModel):
    meaning: str
    translation: str
    nuance: str
    tone: str

# ===== NEW: РєРѕРЅС‚СЂР°РєС‚ РґР»СЏ РЅРѕРІРѕРіРѕ РєР»РёРµРЅС‚Р° (РІРµСЂСЃРёСЏ С‚РёРјР»РёРґР°) =====
class ContextualTranslationRequest(BaseModel):
    selectedText: str = Field(..., min_length=1, max_length=4000)
    surroundingParagraph: str = Field(default="", max_length=12000)
    context: str = Field(default="", max_length=12000)
    sourceLanguage: str | None = None
    targetLanguage: str = "ru"
    instruction: str = Field(default="", max_length=2000)

class ContextualTranslationResponse(BaseModel):
    translation: str
    explanation: str
    nuance: str | None = None
# ===== END NEW =====

@app.get("/api/health")
async def health():
    return {"status": "ok", "provider": os.getenv("LLM_PROVIDER", "unknown"), "model": os.getenv("LLM_MODEL", "unknown")}

@app.post("/api/analyze", response_model=AnalyzeResponse)
@limiter.limit("10/minute")
async def analyze(req: AnalyzeRequest, request: Request):
    logger.info(f"РђРЅР°Р»РёР·: СЏР·С‹Рє={req.language}, РґР»РёРЅР°={len(req.selected_text)}")
    try:
        result = adapter.analyze(req.selected_text, req.context, req.book_title, req.language)


        if not result.translation or result.translation == "РћС€РёР±РєР° С„РѕСЂРјР°С‚Р°":
            logger.warning("РњРѕРґРµР»СЊ РІРµСЂРЅСѓР»Р° РЅРµРєРѕСЂСЂРµРєС‚РЅС‹Р№ JSON")
            raise HTTPException(status_code=502, detail="РќРµРІРµСЂРЅС‹Р№ РѕС‚РІРµС‚ РјРѕРґРµР»Рё: РѕР¶РёРґР°Р»СЃСЏ РІР°Р»РёРґРЅС‹Р№ JSON")

        return AnalyzeResponse(meaning=result.meaning, translation=result.translation, nuance=result.nuance, tone=result.tone)

    except HTTPException:
        raise
    except ValueError as e:
        logger.error(f"РћС€РёР±РєР° РєРѕРЅС„РёРіСѓСЂР°С†РёРё: {e}")
        raise HTTPException(status_code=500, detail=f"РћС€РёР±РєР° РєРѕРЅС„РёРіСѓСЂР°С†РёРё РїСЂРѕРІР°Р№РґРµСЂР°: {e}")
    except TimeoutError as e:
        logger.error(f"РўР°Р№Рј-Р°СѓС‚: {e}")
        raise HTTPException(status_code=504, detail="РџСЂРѕРІР°Р№РґРµСЂ РЅРµ РѕС‚РІРµС‚РёР» РІРѕРІСЂРµРјСЏ (С‚Р°Р№Рј-Р°СѓС‚)")
    except Exception as e:
        logger.error(f"РЎР±РѕР№ РїСЂРѕРІР°Р№РґРµСЂР°: {type(e).__name__}: {e}")
        raise HTTPException(status_code=502, detail=f"РџСЂРѕРІР°Р№РґРµСЂ РІСЂРµРјРµРЅРЅРѕ РЅРµРґРѕСЃС‚СѓРїРµРЅ ({type(e).__name__})")

# ===== NEW: СЌРЅРґРїРѕРёРЅС‚ РґР»СЏ РЅРѕРІРѕРіРѕ РєР»РёРµРЅС‚Р° =====
@app.post("/api/contextual-translation", response_model=ContextualTranslationResponse)
@limiter.limit("10/minute")
async def contextual_translation(req: ContextualTranslationRequest, request: Request, current_user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    logger.info(f"РљРѕРЅС‚РµРєСЃС‚РЅС‹Р№ РїРµСЂРµРІРѕРґ: СЏР·С‹Рє={req.sourceLanguage}, РґР»РёРЅР°={len(req.selectedText)}")
    try:
        # Quota check
        from datetime import date as _date
        today = _date.today()
        quota_log = db.query(QuotaLog).filter(QuotaLog.user_id == current_user.id, QuotaLog.day == today).first()
        used = quota_log.count if quota_log else 0
        if used >= current_user.daily_quota:
            raise HTTPException(status_code=429, detail="Daily quota exceeded", headers={"Retry-After": "86400"})

        adapter = get_adapter()
        result = adapter.analyze(
            req.selectedText,
            req.surroundingParagraph or req.context,
            "",
            req.sourceLanguage or "",
        )

        # Increment quota AFTER successful LLM call
        if not quota_log:
            quota_log = QuotaLog(user_id=current_user.id, day=today, count=0)
            db.add(quota_log)
        quota_log.count += 1
        db.commit()
        remaining = current_user.daily_quota - quota_log.count
        if not result.translation or result.translation == "РћС€РёР±РєР° С„РѕСЂРјР°С‚Р°":
            raise HTTPException(status_code=502, detail="РќРµРІРµСЂРЅС‹Р№ РѕС‚РІРµС‚ РјРѕРґРµР»Рё")
        nuance = result.nuance
        if result.tone:
            nuance = f"{nuance} РћРєСЂР°СЃ: {result.tone}".strip()
        response = ContextualTranslationResponse(
            translation=result.translation,
            explanation=result.meaning,
            nuance=nuance or None,
        )
        response.headers["X-Quota-Left"] = str(remaining)
        return response
    except HTTPException:
        raise
    except TimeoutError as e:
        logger.error(f"РўР°Р№Рј-Р°СѓС‚: {e}")
        raise HTTPException(status_code=504, detail="РџСЂРѕРІР°Р№РґРµСЂ РЅРµ РѕС‚РІРµС‚РёР» РІРѕРІСЂРµРјСЏ")
    except Exception as e:
        logger.error(f"РЎР±РѕР№ РїСЂРѕРІР°Р№РґРµСЂР°: {type(e).__name__}: {e}")
        raise HTTPException(status_code=502, detail=f"РџСЂРѕРІР°Р№РґРµСЂ РІСЂРµРјРµРЅРЅРѕ РЅРµРґРѕСЃС‚СѓРїРµРЅ")
# ===== END NEW =====

@app.post("/api/illustrate")
@limiter.limit("5/minute")
async def illustrate(request: Request):
    raise HTTPException(status_code=501, detail="Р“РµРЅРµСЂР°С†РёСЏ РёР·РѕР±СЂР°Р¶РµРЅРёР№ РЅРµ РїРѕРґРґРµСЂР¶РёРІР°РµС‚СЃСЏ")





