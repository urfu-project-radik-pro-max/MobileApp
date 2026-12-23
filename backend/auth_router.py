"""
Роутер авторизации: register, login, refresh, logout, me
"""
from datetime import date, datetime, timedelta, timezone
from fastapi import APIRouter, Depends, HTTPException, status
from sqlalchemy.orm import Session
from database import get_db
from models_db import User, AuthSession, QuotaLog
from schemas_auth import (
    RegisterIn, LoginIn, TokenOut, UserOut, MeOut
)
from security import (
    hash_password, verify_password,
    create_access_token, create_refresh_token, decode_token,
    get_current_user, ACCESS_TOKEN_EXPIRE_MINUTES, REFRESH_TOKEN_EXPIRE_DAYS
)
import bcrypt
import hashlib

router = APIRouter(prefix="/auth", tags=["auth"])


@router.post("/register", response_model=TokenOut, status_code=201)
def register(body: RegisterIn, db: Session = Depends(get_db)):
    """Регистрация нового пользователя"""
    existing = db.query(User).filter(User.email == body.email).first()
    if existing:
        raise HTTPException(
            status_code=status.HTTP_409_CONFLICT,
            detail="Пользователь с таким email уже существует"
        )
    
    user = User(
        email=body.email,
        password_hash=hash_password(body.password),
        provider="email",
    )
    db.add(user)
    db.commit()
    db.refresh(user)
    
    access_token = create_access_token({"sub": user.email})
    refresh_token = create_refresh_token({"sub": user.email})
    
    # Сохраняем ХЭШ refresh токена (не plaintext!)
    refresh_hash = bcrypt.hashpw(hashlib.sha256(refresh_token.encode("utf-8")).digest(), bcrypt.gensalt()).decode("utf-8")
    
    session = AuthSession(
        user_id=user.id,
        refresh_hash=refresh_hash,
        expires_at=datetime.now(timezone.utc) + timedelta(days=REFRESH_TOKEN_EXPIRE_DAYS),
    )
    db.add(session)
    db.commit()
    
    return TokenOut(
        access_token=access_token,
        refresh_token=refresh_token,
        expires_in=ACCESS_TOKEN_EXPIRE_MINUTES * 60,
    )


@router.post("/login", response_model=TokenOut)
def login(body: LoginIn, db: Session = Depends(get_db)):
    """Вход по email + паролю"""
    user = db.query(User).filter(User.email == body.email).first()
    if not user or not verify_password(body.password, user.password_hash):
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Неверный email или пароль"
        )
    
    access_token = create_access_token({"sub": user.email})
    refresh_token = create_refresh_token({"sub": user.email})
    
    refresh_hash = bcrypt.hashpw(hashlib.sha256(refresh_token.encode("utf-8")).digest(), bcrypt.gensalt()).decode("utf-8")
    
    session = AuthSession(
        user_id=user.id,
        refresh_hash=refresh_hash,
        expires_at=datetime.now(timezone.utc) + timedelta(days=REFRESH_TOKEN_EXPIRE_DAYS),
    )
    db.add(session)
    db.commit()
    
    return TokenOut(
        access_token=access_token,
        refresh_token=refresh_token,
        expires_in=ACCESS_TOKEN_EXPIRE_MINUTES * 60,
    )


@router.post("/refresh", response_model=TokenOut)
def refresh_token_endpoint(
    body: dict,
    db: Session = Depends(get_db)
):
    """Обновление пары токенов (ротация refresh)"""
    refresh_token = body.get("refresh_token")
    if not refresh_token:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="refresh_token не передан"
        )
    
    payload = decode_token(refresh_token)
    if not payload or payload.get("type") != "refresh":
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Невалидный refresh токен"
        )
    
    email = payload.get("sub")
    user = db.query(User).filter(User.email == email).first()
    if not user:
        raise HTTPException(status_code=404, detail="Пользователь не найден")
    
    # Ищем сессию и проверяем ХЭШ
    sessions = db.query(AuthSession).filter(
        AuthSession.user_id == user.id,
        AuthSession.revoked == False,
    ).all()
    
    found_session = None
    for s in sessions:
        if bcrypt.checkpw(hashlib.sha256(refresh_token.encode("utf-8")).digest(), s.refresh_hash.encode("utf-8")):
            found_session = s
            break
    
    if not found_session:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Сессия не найдена или отозвана"
        )
    
    # Ротация: отзываем старый refresh
    found_session.revoked = True
    
    # Выдаём новую пару
    new_access = create_access_token({"sub": user.email})
    new_refresh = create_refresh_token({"sub": user.email})
    
    new_refresh_hash = bcrypt.hashpw(hashlib.sha256(new_refresh.encode("utf-8")).digest(), bcrypt.gensalt()).decode("utf-8")
    
    new_session = AuthSession(
        user_id=user.id,
        refresh_hash=new_refresh_hash,
        expires_at=datetime.now(timezone.utc) + timedelta(days=REFRESH_TOKEN_EXPIRE_DAYS),
    )
    db.add(new_session)
    db.commit()
    
    return TokenOut(
        access_token=new_access,
        refresh_token=new_refresh,
        expires_in=ACCESS_TOKEN_EXPIRE_MINUTES * 60,
    )


@router.post("/logout")
def logout(
    body: dict,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db)
):
    """Выход: отзываем все сессии пользователя"""
    refresh_token = body.get("refresh_token")
    
    if refresh_token:
        sessions = db.query(AuthSession).filter(
            AuthSession.user_id == current_user.id,
            AuthSession.revoked == False,
        ).all()
        for s in sessions:
            if bcrypt.checkpw(hashlib.sha256(refresh_token.encode("utf-8")).digest(), s.refresh_hash.encode("utf-8")):
                s.revoked = True
                break
    
    db.commit()
    return {"detail": "Выход выполнен"}


@router.get("/me", response_model=MeOut)
def me(current_user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    """Информация о пользователе + реальные счётчики квот за сегодня"""
    today = date.today()
    log = db.query(QuotaLog).filter(
        QuotaLog.user_id == current_user.id,
        QuotaLog.day == today,
    ).first()
    used = log.count if log else 0
    return MeOut(
        id=current_user.id,
        email=current_user.email,
        provider=current_user.provider,
        daily_quota=current_user.daily_quota,
        quota_used=used,
        quota_left=max(current_user.daily_quota - used, 0),
    )
