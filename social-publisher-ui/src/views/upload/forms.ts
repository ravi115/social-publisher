import type { Platform, PostType } from '../../api'

// What each post type asks for. The names are the platform's own field names (see the YAML schemas);
// `path` says where the value goes in the body ("snippet.title" is { snippet: { title } }).

export interface Option {
  value: string
  label: string
}

export interface RowColumn {
  key: string
  label: string
  kind: 'text' | 'url' | 'select'
  options?: Option[]
  required?: boolean
}

export interface Field {
  path: string
  label: string
  kind: 'text' | 'textarea' | 'url' | 'number' | 'select' | 'checkbox' | 'tags' | 'rows'
  required?: boolean
  /** Shown under "More" */
  more?: boolean
  hint?: string
  max?: number
  options?: Option[]
  /** A select that sends true or false */
  asBoolean?: boolean
  default?: string
  /** A link to a file: shown with a preview */
  media?: 'image' | 'video' | 'file'
  /** Goes in the query string, not the body */
  query?: boolean
  /** rows: the columns, the limits and how a row becomes an item */
  columns?: RowColumn[]
  min?: number
  maxRows?: number
  build?: (row: Record<string, string>) => unknown
}

export interface PostForm {
  type: PostType
  label: string
  /** After /api/accounts/{id}/ */
  path: string
  fields: Field[]
  /** At least one (exactly one) of these paths must be filled */
  oneOf?: string[]
  note?: string
}

const caption = (max = 2200): Field => ({ path: 'caption', label: 'Caption', kind: 'textarea', max, hint: `Up to ${max.toLocaleString()} characters.` })
const collaborators: Field = { path: 'collaborators', label: 'Collaborators', kind: 'tags', more: true, hint: 'Instagram usernames, separated by commas.' }
const location: Field = { path: 'location_id', label: 'Location ID', kind: 'text', more: true }
const aiGenerated: Field = { path: 'is_ai_generated', label: 'Made with AI', kind: 'checkbox', more: true }

const visibility: Field = {
  path: 'visibility',
  label: 'Who can see it',
  kind: 'select',
  more: true,
  default: 'PUBLIC',
  options: [
    { value: 'PUBLIC', label: 'Anyone' },
    { value: 'CONNECTIONS', label: 'Connections only' },
    { value: 'LOGGED_IN', label: 'Signed-in LinkedIn members' },
  ],
}
const linkedinCommon: Field[] = [
  visibility,
  { path: 'contentCallToActionLabel', label: 'Call-to-action label', kind: 'text', more: true },
  { path: 'contentLandingPage', label: 'Landing page', kind: 'url', more: true },
  { path: 'isReshareDisabledByAuthor', label: 'Do not allow reshares', kind: 'checkbox', more: true },
]
const commentary = (required = false): Field => ({
  path: 'commentary',
  label: 'Text',
  kind: 'textarea',
  required,
  max: 3000,
  hint: 'Up to 3,000 characters.',
})

const yesNo: Option[] = [
  { value: 'true', label: 'Yes' },
  { value: 'false', label: 'No' },
]

export const FORMS: Record<Platform, PostForm[]> = {
  INSTAGRAM: [
    {
      type: 'REEL',
      label: 'Reel',
      path: 'instagram/reels',
      fields: [
        { path: 'video_url', label: 'Video link', kind: 'url', required: true, media: 'video', hint: 'A public HTTPS link Instagram can fetch.' },
        caption(),
        { path: 'cover_url', label: 'Cover link', kind: 'url', media: 'image', more: true },
        { path: 'thumb_offset', label: 'Cover frame (ms)', kind: 'number', more: true, hint: 'Where in the video to take the cover from.' },
        { path: 'share_to_feed', label: 'Also show in the feed', kind: 'checkbox', more: true },
        { path: 'audio_name', label: 'Audio name', kind: 'text', more: true },
        collaborators,
        location,
        aiGenerated,
      ],
    },
    {
      type: 'IMAGE',
      label: 'Image',
      path: 'instagram/images',
      fields: [
        { path: 'image_url', label: 'Image link', kind: 'url', required: true, media: 'image', hint: 'A public HTTPS link Instagram can fetch.' },
        caption(),
        { path: 'alt_text', label: 'Alt text', kind: 'text', more: true },
        collaborators,
        location,
        aiGenerated,
      ],
    },
    {
      type: 'STORY',
      label: 'Story',
      path: 'instagram/stories',
      oneOf: ['image_url', 'video_url'],
      note: 'A story has one image or one video: fill in exactly one link.',
      fields: [
        { path: 'image_url', label: 'Image link', kind: 'url', media: 'image' },
        { path: 'video_url', label: 'Video link', kind: 'url', media: 'video' },
      ],
    },
    {
      type: 'CAROUSEL',
      label: 'Carousel',
      path: 'instagram/carousels',
      fields: [
        {
          path: 'items',
          label: 'Slides',
          kind: 'rows',
          required: true,
          min: 2,
          maxRows: 20,
          hint: '2 to 20 images or videos, in order.',
          columns: [
            {
              key: 'type',
              label: 'Type',
              kind: 'select',
              options: [
                { value: 'image', label: 'Image' },
                { value: 'video', label: 'Video' },
              ],
            },
            { key: 'url', label: 'Link', kind: 'url', required: true },
          ],
          build: (row) => (row.type === 'video' ? { video_url: row.url } : { image_url: row.url }),
        },
        caption(),
        collaborators,
        location,
        aiGenerated,
      ],
    },
  ],
  YOUTUBE: [
    {
      type: 'VIDEO',
      label: 'Video',
      path: 'youtube/videos',
      note: 'The server reads the file from your link and sends it to YouTube, so the link must answer a plain GET and give the file size.',
      fields: [
        { path: 'video_url', label: 'Video link', kind: 'url', required: true, media: 'video' },
        { path: 'snippet.title', label: 'Title', kind: 'text', required: true, max: 100, hint: 'Up to 100 characters.' },
        { path: 'snippet.description', label: 'Description', kind: 'textarea', max: 5000, hint: 'Up to 5,000 characters.' },
        {
          path: 'status.privacyStatus',
          label: 'Privacy',
          kind: 'select',
          default: 'private',
          hint: 'Left out, YouTube makes the video public, so it is always sent.',
          options: [
            { value: 'private', label: 'Private' },
            { value: 'unlisted', label: 'Unlisted' },
            { value: 'public', label: 'Public' },
          ],
        },
        { path: 'thumbnail_url', label: 'Cover link', kind: 'url', media: 'image', more: true },
        { path: 'snippet.tags', label: 'Tags', kind: 'tags', more: true, hint: 'Separated by commas.' },
        { path: 'snippet.categoryId', label: 'Category ID', kind: 'text', more: true },
        { path: 'status.selfDeclaredMadeForKids', label: 'Made for kids', kind: 'select', more: true, asBoolean: true, options: yesNo },
        { path: 'notifySubscribers', label: 'Notify subscribers', kind: 'select', more: true, query: true, asBoolean: true, default: 'true', options: yesNo },
      ],
    },
  ],
  LINKEDIN: [
    { type: 'TEXT', label: 'Text', path: 'linkedin/texts', fields: [commentary(true), ...linkedinCommon] },
    {
      type: 'IMAGE',
      label: 'Images',
      path: 'linkedin/images',
      note: 'One image is a single image post; two or more become a gallery.',
      fields: [
        {
          path: 'images',
          label: 'Images',
          kind: 'rows',
          required: true,
          min: 1,
          maxRows: 20,
          columns: [
            { key: 'image_url', label: 'Link', kind: 'url', required: true },
            { key: 'altText', label: 'Alt text', kind: 'text' },
          ],
          build: (row) => ({ image_url: row.image_url, ...(row.altText ? { altText: row.altText } : {}) }),
        },
        commentary(),
        ...linkedinCommon,
      ],
    },
    {
      type: 'VIDEO',
      label: 'Video',
      path: 'linkedin/videos',
      fields: [
        { path: 'video_url', label: 'Video link', kind: 'url', required: true, media: 'video' },
        { path: 'title', label: 'Title', kind: 'text' },
        commentary(),
        { path: 'thumbnail_url', label: 'Cover link', kind: 'url', media: 'image', more: true },
        { path: 'captions_url', label: 'Captions link (SRT)', kind: 'url', media: 'file', more: true },
        ...linkedinCommon,
      ],
    },
    {
      type: 'DOCUMENT',
      label: 'Document',
      path: 'linkedin/documents',
      fields: [
        { path: 'document_url', label: 'Document link', kind: 'url', required: true, media: 'file', hint: 'PDF, PowerPoint or Word.' },
        { path: 'title', label: 'Title', kind: 'text', required: true },
        commentary(),
        ...linkedinCommon,
      ],
    },
    {
      type: 'ARTICLE',
      label: 'Article',
      path: 'linkedin/articles',
      fields: [
        { path: 'article.source', label: 'Article address', kind: 'url', required: true },
        { path: 'article.title', label: 'Title', kind: 'text' },
        { path: 'article.description', label: 'Summary', kind: 'textarea' },
        commentary(),
        { path: 'article.thumbnail_url', label: 'Cover link', kind: 'url', media: 'image', more: true },
        ...linkedinCommon,
      ],
    },
    {
      type: 'POLL',
      label: 'Poll',
      path: 'linkedin/polls',
      note: 'A poll cannot be edited after it is posted.',
      fields: [
        { path: 'poll.question', label: 'Question', kind: 'text', required: true, max: 140 },
        {
          path: 'poll.options',
          label: 'Options',
          kind: 'rows',
          required: true,
          min: 2,
          maxRows: 4,
          hint: '2 to 4 options.',
          columns: [{ key: 'text', label: 'Option', kind: 'text', required: true }],
          build: (row) => ({ text: row.text }),
        },
        {
          path: 'poll.settings.duration',
          label: 'Open for',
          kind: 'select',
          default: 'THREE_DAYS',
          options: [
            { value: 'ONE_DAY', label: '1 day' },
            { value: 'THREE_DAYS', label: '3 days' },
            { value: 'SEVEN_DAYS', label: '1 week' },
            { value: 'FOURTEEN_DAYS', label: '2 weeks' },
          ],
        },
        commentary(),
        ...linkedinCommon,
      ],
    },
    {
      type: 'RESHARE',
      label: 'Reshare',
      path: 'linkedin/reshares',
      fields: [
        { path: 'reshareContext.parent', label: 'Post to reshare (URN)', kind: 'text', required: true, hint: 'For example urn:li:share:123 or urn:li:ugcPost:123.' },
        commentary(),
        ...linkedinCommon,
      ],
    },
  ],
}
