# Watch GPT Native v0.1
Independent Android proof of concept. Existing web test is unchanged.
First test: install debug APK on Android phone; open official ChatGPT site, log in normally, select an existing conversation, tap 시험 입력, inspect the message, tap 전송 and confirm. Verify that the original conversation receives the reply. If login is blocked, do not bypass; report the exact screen. Embedded OAuth may be unsupported.
The mic controls only try to click a uniquely identified visible official dictation button. They do not use voice mode, read credentials or invoke internal APIs. If the label cannot be identified, report failure and use the official control manually.
WebView uses its own normal session; it does not import cookies. Keep screen on is requested while the test activity is open. Wear OS WebView availability, mic permission, layout and physical buttons remain unverified. Never publish chat URLs or account information to the public repository.
Build via GitHub Actions; debug APK is experimental, not a Play Store release.
