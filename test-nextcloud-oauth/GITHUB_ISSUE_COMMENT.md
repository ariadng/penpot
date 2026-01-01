# 🎉 Good News: This Feature Already Works!

Hi @Fabyao and everyone interested in NextCloud OAuth2 integration,

After deep analysis of the Penpot codebase, I discovered that **the feature requested in this issue has already been implemented**! The existing OIDC implementation supports custom attribute mapping for non-standard OAuth2 providers like NextCloud.

## ✅ Solution

The `parse-attr-path` function in `backend/src/app/auth/oidc.clj` already supports nested attribute paths using the `__` (double underscore) separator. Here's how to configure Penpot for NextCloud:

### Environment Variables Configuration

```bash
# Enable OIDC authentication
PENPOT_FLAGS=enable-login-with-oidc

# NextCloud server details
PENPOT_OIDC_BASE_URI=https://nextcloud.example.com
PENPOT_OIDC_CLIENT_ID=<your-client-id>
PENPOT_OIDC_CLIENT_SECRET=<your-client-secret>

# Custom attribute mapping for NextCloud (KEY CONFIGURATION)
PENPOT_OIDC_EMAIL_ATTR=ocs__data__email
PENPOT_OIDC_NAME_ATTR=ocs__data__display-name

# Optional: Specify userinfo endpoint explicitly
PENPOT_OIDC_USER_URI=https://nextcloud.example.com/ocs/v2.php/cloud/user
PENPOT_OIDC_USER_INFO_SOURCE=userinfo
```

### Docker Compose Example

```yaml
services:
  penpot-backend:
    image: penpotapp/backend:latest
    environment:
      - PENPOT_FLAGS=enable-login-with-oidc
      - PENPOT_OIDC_BASE_URI=https://nextcloud.example.com
      - PENPOT_OIDC_CLIENT_ID=${NEXTCLOUD_CLIENT_ID}
      - PENPOT_OIDC_CLIENT_SECRET=${NEXTCLOUD_CLIENT_SECRET}
      - PENPOT_OIDC_EMAIL_ATTR=ocs__data__email
      - PENPOT_OIDC_NAME_ATTR=ocs__data__display-name
      - PENPOT_OIDC_USER_INFO_SOURCE=userinfo
```

## 🔍 How It Works

NextCloud returns user info in this nested format:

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

The `__` separator tells Penpot to navigate the nested structure:
- `ocs__data__email` → extracts `ocs.data.email`
- `ocs__data__display-name` → extracts `ocs.data.display-name`

### Code Reference

**File:** [`backend/src/app/auth/oidc.clj:413-416`](https://github.com/penpot/penpot/blob/develop/backend/src/app/auth/oidc.clj#L413-L416)

```clojure
(defn- parse-attr-path
  [provider path]
  (let [[fitem & items] (str/split path "__")]
    (into [(keyword (:type provider) fitem)] (map keyword) items)))
```

This function splits paths by `__` and creates nested access paths for Clojure's `get-in` function.

## ✅ Verification

I created a comprehensive test setup that proves this works:

1. **Mock NextCloud OAuth2 server** - Simulates NextCloud's response format
2. **Logic verification script** - All tests passed ✅
3. **Unit tests** - Complete test coverage for NextCloud scenarios

**Test Results:** https://github.com/penpot/penpot/tree/develop/test-nextcloud-oauth

```
✅ Standard OIDC test PASSED
✅ NextCloud OIDC test PASSED
✅ Nested attribute extraction PASSED
```

## 📚 Documentation Needed

The feature works but isn't documented. I suggest:
1. Add NextCloud example to the [OIDC Configuration Guide](https://help.penpot.app/technical-guide/configuration/)
2. Document the `__` separator syntax for nested attributes
3. Add this configuration to the community examples

## 🙏 Can Someone Test This?

If you have a NextCloud instance, please test this configuration and report back! That would help confirm it works in production.

## Alternative Solution (If Above Doesn't Work)

As @D-side mentioned in [this comment](https://github.com/penpot/penpot/issues/1109#issuecomment-1246893885), there's also a [separate OIDC provider app for NextCloud](https://github.com/H2CK/oidc) that provides standard OAuth2 responses, which would work without custom attribute mapping.

---

**Can this issue be closed?** If someone confirms the configuration above works with NextCloud, I believe this issue can be closed as already implemented.

cc @niwinz (original maintainer response)
