// Gives platforms a permanent HTTPS redirect address. It forwards the login code to the
// app on your own machine and stores and logs nothing.
const TARGET = process.env.TARGET_BASE ?? "http://localhost:8080";
const PATHS = new Set(["/callback/youtube", "/callback/linkedin", "/callback/instagram"]);

export const handler = async (event) => {
  if (!PATHS.has(event.rawPath)) return { statusCode: 404, body: "Not found" };
  const query = event.rawQueryString ? `?${event.rawQueryString}` : "";
  return {
    statusCode: 302,
    headers: { location: `${TARGET}${event.rawPath}${query}`, "cache-control": "no-store", "referrer-policy": "no-referrer" },
  };
};
