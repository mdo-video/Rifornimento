"""Generate Android Firebase *client* app config from a GitHub Actions secret.
Never accept a service account file or raw Gemini key."""
import json, os, pathlib, sys
source = json.loads(os.environ["FIREBASE_CONFIG"])
project = source["project_info"]
clients = [c for c in source["client"]
           if c["client_info"].get("android_client_info", {}).get("package_name") == "com.mdovideo.rifornimento"]
assert len(clients) == 1, "Android Firebase package must match"
client = clients[0]
result = dict(appId=client["client_info"]["mobilesdk_app_id"],
              projectId=project["project_id"], projectNumber=project["project_number"],
              firebaseClientKey=client["api_key"][0]["current_key"])
assert all(isinstance(v, str) and v for v in result.values())
out = pathlib.Path(sys.argv[1])
out.parent.mkdir(parents=True, exist_ok=True)
out.write_text(json.dumps(result), encoding="utf-8")
print("Firebase client configuration prepared; no credentials printed")
