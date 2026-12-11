#!/usr/bin/env python3
"""In ma OTP hien tai cho tai khoan ky duyet (thay cho ung dung Google Authenticator khi demo).
    python3 tools/totp.py                  # khoa mau cua lanhdao.hvm
    python3 tools/totp.py <KHOA_BASE32>    # khoa duoc cap khi ADMIN tao tai khoan SIGNER
"""
import base64, hashlib, hmac, struct, sys, time

secret = sys.argv[1] if len(sys.argv) > 1 else "JBSWY3DPEHPK3PXP"
key = base64.b32decode(secret.upper() + "=" * (-len(secret) % 8))
now = time.time()
h = hmac.new(key, struct.pack(">Q", int(now // 30)), hashlib.sha1).digest()
o = h[-1] & 0x0F
code = (struct.unpack(">I", h[o:o + 4])[0] & 0x7FFFFFFF) % 1_000_000
print(f"{code:06d}  (con hieu luc {30 - int(now) % 30} giay; moi ma chi dung duoc mot lan)")
