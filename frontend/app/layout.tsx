import type { Metadata } from "next";
import "./globals.css";

export const metadata: Metadata = {
  title: "LLM Summarizer",
  description: "LLM-powered text summarization with schema-validated output",
};

export default function RootLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  return (
    <html lang="en">
      <body>{children}</body>
    </html>
  );
}
