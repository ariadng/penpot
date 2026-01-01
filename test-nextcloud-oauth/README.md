# NextCloud OAuth2 Integration Test Setup

This directory contains test infrastructure for verifying Penpot's OIDC integration with NextCloud's non-standard OAuth2 response format.

## Issue Context

Testing solution for [Issue #1109 - NextCloud OAuth2 Integration](https://github.com/penpot/penpot/issues/1109)

## What We're Testing

NextCloud returns OAuth2 userinfo in a non-standard nested format:

```json
{
  "ocs": {
    "data": {
      "id": "user123",
      "email": "user@example.com",
      "display-name": "John Doe"
    }
  }
}
```

Penpot's OIDC implementation should support this via:
- `PENPOT_OIDC_EMAIL_ATTR=ocs__data__email`
- `PENPOT_OIDC_NAME_ATTR=ocs__data__display-name`

## Files

- **mock_nextcloud_oauth.py** - Flask server simulating NextCloud's OAuth2 endpoints
- **test_attr_parsing.clj** - Clojure unit tests for attribute path parsing
- **requirements.txt** - Python dependencies

## Running the Mock Server

```bash
cd test-nextcloud-oauth
pip install -r requirements.txt
python mock_nextcloud_oauth.py
```

Server will start on http://localhost:5555

## Testing Approach

1. **Unit Tests**: Test the `parse-attr-path` function with NextCloud paths
2. **Integration Test**: Run mock server and configure Penpot to use it
3. **Verification**: Confirm user attributes are extracted correctly

## Expected Results

The `parse-attr-path` function should convert:
- `"ocs__data__email"` → `[:oidc/ocs :data :email]`
- `"ocs__data__display-name"` → `[:oidc/ocs :data :display-name]`

Clojure's `(get-in props [:oidc/ocs :data :email])` should then extract the email from the nested structure.
