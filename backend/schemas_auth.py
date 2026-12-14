from pydantic import BaseModel, EmailStr, Field


class RegisterIn(BaseModel):
    email: EmailStr
    password: str = Field(min_length=8, description="Минимум 8 символов")


class LoginIn(BaseModel):
    email: EmailStr
    password: str


class TokenOut(BaseModel):
    access_token: str
    refresh_token: str
    token_type: str = "bearer"
    expires_in: int  # секунды до истечения access_token


class UserOut(BaseModel):
    id: int
    email: str
    provider: str
    daily_quota: int


class MeOut(UserOut):
    quota_used: int
    quota_left: int