"""One-time Spotify sign-in (PKCE, no client secret). Saves the sign-in to spotify.json, readable only by you. Prints no tokens."""
import base64, hashlib, http.server, json, os, secrets, subprocess, sys, time, urllib.parse, urllib.request
CLIENT = sys.argv[1]; REDIRECT = "http://127.0.0.1:8888/callback"
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "spotify.json")
SCOPES = "user-read-playback-state user-modify-playback-state user-read-currently-playing user-library-read user-library-modify playlist-read-private playlist-read-collaborative user-read-recently-played user-top-read"
verifier = secrets.token_urlsafe(64); state = secrets.token_urlsafe(16); result = {}
challenge = base64.urlsafe_b64encode(hashlib.sha256(verifier.encode()).digest()).rstrip(b"=").decode()

class H(http.server.BaseHTTPRequestHandler):
    def log_message(self, *a): pass
    def do_GET(self):
        u = urllib.parse.urlparse(self.path); q = dict(urllib.parse.parse_qsl(u.query))
        ok = u.path == "/callback" and secrets.compare_digest(q.get("state", ""), state)
        if ok: result.update(q)
        self.send_response(200 if ok else 404); self.send_header("Content-Type", "text/plain; charset=utf-8"); self.end_headers()
        self.wfile.write(("Spotify is linked. You can close this tab." if ok and "code" in q else "Not linked. Go back to Claude.").encode())

srv = http.server.HTTPServer(("127.0.0.1", 8888), H); srv.timeout = 5
url = "https://accounts.spotify.com/authorize?" + urllib.parse.urlencode(dict(client_id=CLIENT, response_type="code", redirect_uri=REDIRECT, scope=SCOPES, state=state, code_challenge_method="S256", code_challenge=challenge))
subprocess.run(["open", url]); print("sign-in page opened", flush=True)
end = time.time() + 900
while not result and time.time() < end: srv.handle_request()
if "code" not in result: sys.exit("not linked: " + result.get("error", "timed out"))
body = urllib.parse.urlencode(dict(client_id=CLIENT, grant_type="authorization_code", code=result["code"], redirect_uri=REDIRECT, code_verifier=verifier)).encode()
try: r = json.load(urllib.request.urlopen(urllib.request.Request("https://accounts.spotify.com/api/token", body), timeout=30))
except urllib.error.HTTPError as e: sys.exit("token exchange failed: HTTP %d" % e.code)
fd = os.open(OUT, os.O_WRONLY | os.O_CREAT | os.O_TRUNC, 0o600)
with os.fdopen(fd, "w") as f: json.dump(dict(client=CLIENT, refresh=r["refresh_token"]), f)
print("linked; scopes:", r.get("scope"))
