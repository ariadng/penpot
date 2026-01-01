#!/usr/bin/env python3
"""
Mock NextCloud OAuth2 server for testing Penpot OIDC integration.
Simulates NextCloud's non-standard OAuth2 response format.
"""

from flask import Flask, request, jsonify, redirect
import secrets
import time

app = Flask(__name__)

# In-memory storage for tokens and codes
auth_codes = {}
access_tokens = {}

# Mock NextCloud user data
MOCK_USERS = {
    "testuser": {
        "ocs": {
            "meta": {
                "status": "ok",
                "statuscode": 100
            },
            "data": {
                "id": "testuser123",
                "email": "testuser@nextcloud.local",
                "display-name": "Test User",
                "enabled": True
            }
        }
    }
}


@app.route("/.well-known/openid-configuration")
def openid_configuration():
    """OpenID Connect Discovery endpoint"""
    base_url = "http://localhost:5555"
    return jsonify({
        "issuer": base_url,
        "authorization_endpoint": f"{base_url}/authorize",
        "token_endpoint": f"{base_url}/token",
        "userinfo_endpoint": f"{base_url}/userinfo",
        "jwks_uri": f"{base_url}/jwks",
        "response_types_supported": ["code"],
        "subject_types_supported": ["public"],
        "id_token_signing_alg_values_supported": ["RS256"]
    })


@app.route("/authorize")
def authorize():
    """OAuth2 authorization endpoint"""
    client_id = request.args.get("client_id")
    redirect_uri = request.args.get("redirect_uri")
    state = request.args.get("state")

    print(f"[AUTH] client_id={client_id}, redirect_uri={redirect_uri}, state={state}")

    # Generate authorization code
    auth_code = secrets.token_urlsafe(32)
    auth_codes[auth_code] = {
        "client_id": client_id,
        "user": "testuser",
        "created_at": time.time()
    }

    # Redirect back to Penpot with authorization code
    return redirect(f"{redirect_uri}?code={auth_code}&state={state}")


@app.route("/token", methods=["POST"])
def token():
    """OAuth2 token endpoint"""
    grant_type = request.form.get("grant_type")
    code = request.form.get("code")
    client_id = request.form.get("client_id")
    client_secret = request.form.get("client_secret")

    print(f"[TOKEN] grant_type={grant_type}, code={code}, client_id={client_id}")

    if grant_type != "authorization_code":
        return jsonify({"error": "unsupported_grant_type"}), 400

    if code not in auth_codes:
        return jsonify({"error": "invalid_grant"}), 400

    auth_data = auth_codes[code]

    # Generate access token
    access_token = secrets.token_urlsafe(32)
    access_tokens[access_token] = {
        "user": auth_data["user"],
        "client_id": client_id,
        "created_at": time.time()
    }

    # Clean up used authorization code
    del auth_codes[code]

    print(f"[TOKEN] Issued access token for user: {auth_data['user']}")

    return jsonify({
        "access_token": access_token,
        "token_type": "Bearer",
        "expires_in": 3600,
        "refresh_token": secrets.token_urlsafe(32),
        "scope": "openid profile email"
    })


@app.route("/userinfo")
def userinfo():
    """
    NextCloud-style userinfo endpoint.
    Returns non-standard nested JSON structure.
    """
    auth_header = request.headers.get("Authorization")

    if not auth_header or not auth_header.startswith("Bearer "):
        return jsonify({"error": "unauthorized"}), 401

    access_token = auth_header.replace("Bearer ", "")

    if access_token not in access_tokens:
        return jsonify({"error": "invalid_token"}), 401

    token_data = access_tokens[access_token]
    user_id = token_data["user"]

    print(f"[USERINFO] Returning NextCloud-style data for user: {user_id}")

    # Return NextCloud's non-standard response format
    user_data = MOCK_USERS.get(user_id, MOCK_USERS["testuser"])

    print(f"[USERINFO] Response: {user_data}")

    return jsonify(user_data)


@app.route("/jwks")
def jwks():
    """Mock JWKS endpoint (not used in our test but required for OIDC)"""
    return jsonify({"keys": []})


@app.route("/health")
def health():
    """Health check endpoint"""
    return jsonify({
        "status": "ok",
        "users": list(MOCK_USERS.keys())
    })


if __name__ == "__main__":
    print("=" * 80)
    print("Mock NextCloud OAuth2 Server")
    print("=" * 80)
    print("\nEndpoints:")
    print("  Discovery:     http://localhost:5555/.well-known/openid-configuration")
    print("  Authorization: http://localhost:5555/authorize")
    print("  Token:         http://localhost:5555/token")
    print("  UserInfo:      http://localhost:5555/userinfo")
    print("  Health:        http://localhost:5555/health")
    print("\nMock user credentials:")
    print("  User ID: testuser123")
    print("  Email:   testuser@nextcloud.local")
    print("  Name:    Test User")
    print("\nStarting server on http://localhost:5555...")
    print("=" * 80)

    app.run(host="0.0.0.0", port=5555, debug=True)
