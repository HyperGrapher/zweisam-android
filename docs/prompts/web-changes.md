# Prompt for the web repository

Paste everything in the box below into Claude Code with **`HyperGrapher/zweisam-stt`** attached. It leads to one small pull request there. Merge it before A1 is tried on the phone. A0 doesn't need it.

It changes nothing for Susi's iPhone: no page, no database table and no variable. Rotating a password still signs out every device.

The code was tried in a copy of the web app at `063b2a7`: it builds, passes the type check, and both addresses gave every answer in the table, with a stand-in for Convex.

````
Add two addresses to this web app, so that the Android app (github.com/HyperGrapher/zweisam-android) can sign in and get tokens for Convex. Work on a new branch android-sign-in and open one pull request. I merge it myself. Change nothing else.

Read CLAUDE.md, docs/plan/sign-in.md, docs/plan/architecture.md and everything in src/server/ first. If the code there has changed so that the files below no longer fit, keep the behaviour and adapt the code.

POST /api/app/sign-in, JSON { email, password }
- 200 { person, session, token }
- 401 { reason: "wrong" }
- 429 { reason: "locked" }
- 400 or 503 { reason: "failed" }

POST /api/app/token, header "Authorization: Bearer <session>", no body
- 200 { person, token } and also session when the old one is due for renewal
- 401 { reason: "signed_out" }

Every answer has "Cache-Control: private, no-store". No cookie is read or set. session and token are the same ones the website uses, so the 90 days, the renewal after 7 days, the limit of 5 wrong tries and signing out by a new password all hold here too. Add no CORS headers: the Android app needs none, and other websites must not be able to read the answers.

1. src/server/app-api.ts

```ts
import type { env as serverEnv } from "#/env.server";
import { createSession, readSession } from "./session";
import type { SignInResult } from "./sign-in";
import { createPersonToken } from "./token";

/** For the Android app. It has no cookie, so it sends its session by itself. */

type Env = typeof serverEnv;
type CheckSignIn = (input: {
	email: string;
	password: string;
}) => Promise<SignInResult>;

const answer = (status: number, body: object) =>
	Response.json(body, {
		status,
		headers: { "Cache-Control": "private, no-store" },
	});

const MAX_BODY = 4000;

export async function appSignIn(
	env: Env,
	request: Request,
	check: CheckSignIn,
): Promise<Response> {
	const text = await request.text();
	let input: { email?: unknown; password?: unknown } | null = null;
	if (text.length <= MAX_BODY) {
		try {
			input = JSON.parse(text);
		} catch {
			// The answer below says it.
		}
	}
	const { email, password } = input ?? {};
	if (
		typeof email !== "string" ||
		typeof password !== "string" ||
		email.length > 320 ||
		password.length > 512
	) {
		return answer(400, { reason: "failed" });
	}
	try {
		const result = await check({ email, password });
		if (!result.ok) {
			return answer(result.reason === "locked" ? 429 : 401, {
				reason: result.reason,
			});
		}
		const { person } = result;
		return answer(200, {
			person,
			session: await createSession(env, person),
			token: await createPersonToken(env, person),
		});
	} catch (error) {
		// The name only: a message could repeat what was typed.
		console.error("App sign-in failed:", error instanceof Error && error.name);
		return answer(503, { reason: "failed" });
	}
}

/** A token for Convex. `session` is there only when the phone has to keep a new one. */
export async function appToken(env: Env, request: Request): Promise<Response> {
	const sent = request.headers
		.get("authorization")
		?.match(/^Bearer (\S+)$/)?.[1];
	const known = await readSession(env, sent);
	if (!known) return answer(401, { reason: "signed_out" });
	const { person, renew } = known;
	return answer(200, {
		person,
		token: await createPersonToken(env, person),
		...(renew && { session: await createSession(env, person) }),
	});
}
```

2. src/routes/api/app/sign-in.ts

```ts
import { createFileRoute } from "@tanstack/react-router";
import { env } from "#/env.server";
import { appSignIn } from "#/server/app-api";
import { convexLimiter } from "#/server/convex";
import { visitorAddress } from "#/server/cookie";
import { checkSignIn } from "#/server/sign-in";

export const Route = createFileRoute("/api/app/sign-in")({
	server: {
		handlers: {
			POST: ({ request }) => {
				const address = visitorAddress();
				return appSignIn(env, request, async (input) =>
					checkSignIn(env, await convexLimiter(), { ...input, address }),
				);
			},
		},
	},
});
```

3. src/routes/api/app/token.ts

```ts
import { createFileRoute } from "@tanstack/react-router";
import { env } from "#/env.server";
import { appToken } from "#/server/app-api";

export const Route = createFileRoute("/api/app/token")({
	server: {
		handlers: { POST: ({ request }) => appToken(env, request) },
	},
});
```

Let the build write src/routeTree.gen.ts. Don't edit it by hand.

4. Tests in src/server/, in the style of auth.test.ts:
- right password, wrong password, locked, broken JSON, a body over 4000 characters, a password that is no text, and a check that throws (503, and the log has neither the email nor the password)
- token without a header, with a changed session, with a session made for another password, with a fresh one (no new session in the answer) and with one older than 7 days (a new session, and it works)

5. Docs
- docs/plan/sign-in.md: a short section "Android app" with the two addresses and their answers.
- docs/plan/progress.md: a line under the milestones.
- CLAUDE.md, under Rules: "An installed Android app uses this backend and can't be updated at the same moment. Don't rename or remove a Convex function it calls, or add a required argument or a new value to an answer it reads, without a change there first. The list is in docs/plan/backend.md of HyperGrapher/zweisam-android. It also loads public/asr/c2e03f2/ and public/asr/clips/. Keep them, also when the web app moves to a newer model."

Checks: pnpm check, pnpm typecheck, pnpm test and pnpm build pass. Then start the built server and call both addresses once with curl. Never print a real password, session or token.

In the pull request, tell me what changed, how you checked it, and how I can try it after the merge without a password in a command line: POST /api/app/token without a header has to answer 401 with {"reason":"signed_out"}.
````
