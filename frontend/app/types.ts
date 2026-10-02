export type Sentiment = "POSITIVE" | "NEUTRAL" | "NEGATIVE";

export interface SummaryRequest {
  text: string;
  maxLength: number;
}

export interface SummaryResponse {
  summary: string;
  sentiment: Sentiment;
  keywords: string[];
}

export interface ApiError {
  status: number;
  error: string;
  message: string;
  timestamp: string;
}
