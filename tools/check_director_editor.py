"""Run with Playwright and Chromium. All browser requests are intercepted locally."""
import base64
import json
from pathlib import Path

from playwright.sync_api import sync_playwright


def main():
    root = Path(__file__).resolve().parents[1] / "src/main/resources/assets/lensbridge"
    html = (root / "ui/index.html").read_text()
    image = base64.b64encode((root / "textures/particle/studio_pollen.png").read_bytes()).decode()
    errors = []

    def respond(route):
        request = route.request
        if request.resource_type == "document":
            route.fulfill(content_type="text/html", body=html)
            return
        if "/api/" not in request.url:
            route.abort()
            return
        args = json.loads(request.post_data or "{}")
        value = {"world": "test", "dimension": "overworld", "tripods": []}
        if args.get("action") == "frame":
            result = {"type": "image", "data": image}
        else:
            result = {"type": "text", "text": json.dumps({} if args.get("action") == "scene_info" else value)}
        route.fulfill(json={"content": [result]})

    with sync_playwright() as pw:
        browser = pw.chromium.launch(headless=True, args=["--disable-gpu"])
        page = browser.new_page(viewport={"width": 1366, "height": 900})
        page.route("**/*", respond)
        page.on("pageerror", lambda exc: errors.append(str(exc)))
        page.set_default_timeout(5000)
        page.goto("https://director.invalid/")

        def ready():
            page.wait_for_function("""() => ['working','filmStatus'].every(id => document.getElementById(id).hidden)
                && !document.getElementById('skyForm').disabled""")
            assert not errors, errors
            assert not page.inner_text("#feedback"), page.inner_text("#feedback")

        def click(*ids):
            for selector in ids:
                page.click("#" + selector)
                ready()

        def load(y, pitch):
            keys = [dict(x=1, y=y, z=1, yaw=0, pitch=pitch, roll=0, focus=5, fov=55,
                         ease="smooth", time=t) for t in [0, 4]]
            shot = dict(keys=keys, fps=24, aperture=0, speed=0, aspect="16:9")
            page.set_input_files("#import", dict(name="camera.json", mimeType="application/json",
                                                  buffer=json.dumps(shot).encode()))
            ready()

        def save(which):
            with page.expect_download() as download:
                page.click("#" + which)
            return json.loads(download.value.path().read_text())

        click("directorMode")
        load(10, 0)
        click("copyKey", "queueFromEditor", "skyButton", "fxTab", "fxTypes button:first-child",
              "skyApply", "back", "undo")
        shot = save("save")
        assert len(shot["keys"]) == 2 and shot["effects"][0]["kind"] == "pollen"
        click("filmMode", "copyShot", "back", "skyButton", "fxTypes button:nth-child(2)", "skyApply")
        page.select_option("#fps", "30")
        ready()
        click("filmMode", "undoFilm")
        film = save("saveFilm")
        assert len(film["shots"]) == 1 and len(film["effects"]) == 2 and film["fps"] == 30
        click("back")
        load(2048, -90)
        click("skyButton", "fxTab", "fxTypes button:first-child", "skyApply")
        bounded = save("save")
        assert bounded["effects"][0]["y"] == 2048
        click("back", "directorMode")
        assert save("save") == bounded
        browser.close()
    print("Cross-panel undo, effect placement and draft restore passed")


if __name__ == "__main__":
    main()
