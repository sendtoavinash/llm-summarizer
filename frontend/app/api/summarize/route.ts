import { NextRequest, NextResponse } from "next/server";

const BACKEND_URL = process.env.BACKEND_URL ?? "http://localhost:8082";

/**
 * Server-side proxy to the Spring Boot backend. Running the call from the
 * server avoids browser CORS entirely and keeps the backend URL out of the
 * client bundle.
 */
export async function POST(req: NextRequest) {
  let body: unknown;
  try {
    body = await req.json();
  } catch {
    return NextResponse.json(
      { message: "Invalid JSON body" },
      { status: 400 }
    );
  }

  try {
    const res = await fetch(`${BACKEND_URL}/api/v1/summarize`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(body),
      // Never cache summarization results at the fetch layer.
      cache: "no-store",
    });

    const text = await res.text();
    const data = text ? JSON.parse(text) : null;
    return NextResponse.json(data, { status: res.status });
  } catch (err) {
    console.error("Failed to reach backend:", err);
    return NextResponse.json(
      { message: "Unable to reach summarization service" },
      { status: 502 }
    );
  }
}
