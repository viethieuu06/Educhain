-- Chong phat lai OTP: luu buoc thoi gian TOTP da dung gan nhat
ALTER TABLE users ADD COLUMN last_otp_step BIGINT NOT NULL DEFAULT 0;
