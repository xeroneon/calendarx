import { Link } from '@tanstack/react-router'

/** Paper Daylight Rail app mark (same source as the favicon and launcher icon). */
export function BrandMark({ size = 28 }: { size?: number }) {
  return <img className="cl-brand-mark" src="/favicon.svg" alt="" width={size} height={size} />
}

export function BrandWordmark({ large = false }: { large?: boolean }) {
  return <span className={`cl-brand-word${large ? ' cl-brand-word--lg' : ''}`}>CalendarX</span>
}

export function BrandLink() {
  return (
    <Link to="/" activeProps={{}} className="cl-brand">
      <BrandMark />
      <BrandWordmark />
    </Link>
  )
}
