import { FiExternalLink } from 'react-icons/fi'
import { API_ROOT } from '../api'
import { CodeBlock } from '../components/CopyButton'
import { ColorCard } from '../components/Feedback'

const SWAGGER = `${API_ROOT}/swagger-ui.html`
const TAGS = ['Upload', 'Instagram', 'YouTube', 'LinkedIn']

/** A short guide, not a reference: Swagger is the reference. */
export function Developers() {
  const base = `${window.location.origin}${API_ROOT}`
  const key = `-H "X-API-Key: <your key>"`
  const json = `-H "Content-Type: application/json"`

  return (
    <div className="dev">
      <ColorCard tone="purple" title="Quick start" subtitle="Four steps, using this installation's address.">
        <ol className="guide">
          <li>
            <h3>Send your key with every call</h3>
            <p>It is the APP_API_KEY of this installation. List the platforms to check it works.</p>
            <CodeBlock label="check the key" text={`curl ${key} ${base}/api/platforms/supported`} />
          </li>
          <li>
            <h3>Connect an account</h3>
            <p>Sign in once per account in <a href="#accounts">Accounts</a>. Then list accounts and take the <code>id</code> of the one to post with.</p>
            <CodeBlock label="list accounts" text={`curl ${key} ${base}/api/accounts`} />
          </li>
          <li>
            <h3>Make the first upload</h3>
            <p>Send the platform's own fields plus public HTTPS links to your files. You get <code>202</code> and an <code>upload_id</code> at once.</p>
            <CodeBlock
              label="upload a reel"
              text={`curl -X POST ${key} ${json} \\\n  ${base}/api/accounts/<account id>/instagram/reels \\\n  -d '{ "video_url": "https://example.com/reel.mp4", "caption": "Hello" }'`}
            />
          </li>
          <li>
            <h3>Read its status</h3>
            <CodeBlock label="read the status" text={`curl ${key} ${base}/api/accounts/<account id>/uploads/<upload id>`} />
          </li>
        </ol>
      </ColorCard>

      <ColorCard tone="orange" title="Examples" subtitle="One call for each kind of post. The key is always a placeholder.">
        <h3>YouTube video</h3>
        <CodeBlock
          label="upload a YouTube video"
          text={`curl -X POST ${key} ${json} \\\n  ${base}/api/accounts/<account id>/youtube/videos \\\n  -d '{ "video_url": "https://example.com/video.mp4",\n        "snippet": { "title": "My video", "description": "About it" },\n        "status": { "privacyStatus": "private" } }'`}
        />
        <h3>LinkedIn text post</h3>
        <CodeBlock
          label="post text on LinkedIn"
          text={`curl -X POST ${key} ${json} \\\n  ${base}/api/accounts/<account id>/linkedin/texts \\\n  -d '{ "commentary": "Hello LinkedIn", "visibility": "PUBLIC" }'`}
        />
        <h3>Status of an upload</h3>
        <CodeBlock label="upload status" text={`curl ${key} "${base}/api/accounts/<account id>/uploads?status=FAILED&size=10"`} />
      </ColorCard>

      <ColorCard tone="green" title="How uploads work">
        <ul className="plain">
          <li>The call returns <code>202</code> with an <code>upload_id</code>. The work continues in the background and survives a restart.</li>
          <li>
            The status moves <code>ACCEPTED</code>, <code>PROCESSING</code>, <code>PUBLISHING</code>, <code>PUBLISHED</code>; or ends in <code>FAILED</code>.
          </li>
          <li>When it is <code>PUBLISHED</code> you get <code>post_id</code> and a <code>permalink</code>. When it is <code>FAILED</code>, <code>error</code> says who failed (the platform, the network or our service) and why.</li>
          <li>A retry is a new call: the same request sent twice is two posts, as on the platform itself.</li>
          <li>We do not host files. Send public HTTPS links; for YouTube and LinkedIn the server reads the file from the link, so it must answer a plain GET with the file size.</li>
        </ul>
      </ColorCard>

      <ColorCard tone="cyan" title="Swagger: the full reference" subtitle="Every call, field and error, grouped by tag.">
        <div className="actions">
          <a className="button primary" href={SWAGGER} target="_blank" rel="noreferrer">
            Open Swagger UI <FiExternalLink aria-hidden="true" />
          </a>
          <a className="button" href={`${API_ROOT}/social-publisher.yaml`} target="_blank" rel="noreferrer">
            Spec file (YAML) <FiExternalLink aria-hidden="true" />
          </a>
        </div>
        <ul className="tag-links">
          {TAGS.map((tag) => (
            <li key={tag}>
              <a href={`${SWAGGER}#/${tag}`} target="_blank" rel="noreferrer">
                {tag} <FiExternalLink aria-hidden="true" />
              </a>
            </li>
          ))}
        </ul>
      </ColorCard>
    </div>
  )
}
