from sqlalchemy import Column, Integer, String, DateTime, Date, Boolean, ForeignKey, UniqueConstraint
from sqlalchemy.sql import func
from database import Base


class User(Base):
    __tablename__ = 'users'
    
    id = Column(Integer, primary_key=True, index=True)
    email = Column(String, unique=True, index=True, nullable=False)
    password_hash = Column(String, nullable=True)  # NULL для соцсетей
    provider = Column(String, default="email")
    provider_user_id = Column(String, nullable=True)
    created_at = Column(DateTime, default=func.now())
    daily_quota = Column(Integer, default=50)


class AuthSession(Base):
    __tablename__ = 'auth_sessions'
    
    id = Column(Integer, primary_key=True, index=True)
    user_id = Column(Integer, ForeignKey('users.id', ondelete='CASCADE'), index=True)
    refresh_hash = Column(String, nullable=False)
    created_at = Column(DateTime, default=func.now())
    expires_at = Column(DateTime, nullable=False)
    revoked = Column(Boolean, default=False)


class QuotaLog(Base):
    __tablename__ = 'quota_logs'
    
    id = Column(Integer, primary_key=True, index=True)
    user_id = Column(Integer, ForeignKey('users.id', ondelete='CASCADE'))
    day = Column(Date, nullable=False)
    count = Column(Integer, default=0)
    
    __table_args__ = (
        UniqueConstraint('user_id', 'day', name='uq_user_day'),
    )