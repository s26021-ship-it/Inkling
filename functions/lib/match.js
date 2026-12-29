const THUMBNAIL_HOST = "search1.kakaocdn.net";
const CONTENTS_MAX_LENGTH = 1000;
const NAME_MAX_LENGTH = 300;

function isIsbn13(text) {
  if (!/^[0-9]{13}$/.test(text)) return false;
  const sum = [...text].reduce((total, digit, index) => total + Number(digit) * (index % 2 ? 3 : 1), 0);
  return sum % 10 === 0;
}

function toIsbn13(text) {
  if (isIsbn13(text)) return text;
  if (!/^[0-9]{9}[0-9Xx]$/.test(text)) return null;
  const body = `978${text.slice(0, 9)}`;
  const sum = [...body].reduce((total, digit, index) => total + Number(digit) * (index % 2 ? 3 : 1), 0);
  return body + ((10 - (sum % 10)) % 10);
}

// 요청 형식이 아니면 null. 제목으로 찾으려면 저자도 있어야 한다.
function readQuery(body) {
  if (typeof body !== "object" || body === null || Array.isArray(body)) return null;
  const texts = {};
  for (const name of ["isbn", "title", "author", "publisher"]) {
    const value = body[name] ?? "";
    if (typeof value !== "string" || value.length > NAME_MAX_LENGTH) return null;
    texts[name] = value.trim();
  }
  if (texts.isbn && !isIsbn13(texts.isbn)) return null;
  if (!texts.isbn && !(texts.title && texts.author)) return null;
  return texts;
}

// "C++", "C#"과 권차 "(상)", "2"는 남겨야 다른 권의 표지가 붙지 않는다.
function toMatchKey(text) {
  return text.normalize("NFC").toLowerCase().replace(/(?![#+])[\s\p{P}\p{S}]/gu, "");
}

// 도서관은 "(주)민음사", 카카오는 "민음사"처럼 적기도 한다.
function toPublisherKey(text) {
  return toMatchKey(text.normalize("NFKC").replace(/\(주\)|\(유\)|주식회사|유한회사/g, ""));
}

function hasIsbn(document, isbn) {
  return String(document.isbn ?? "").split(/\s+/).some((candidate) => toIsbn13(candidate) === isbn);
}

function isSameBook(document, title, author, publisher) {
  // 역할 표기가 남은 저자 글은 누가 지은이인지 알 수 없다.
  if (!title || !author || /[;:]/.test(author)) return false;
  if (toMatchKey(String(document.title ?? "")) !== toMatchKey(title)) return false;
  // 출판사가 다르면 다른 판의 표지다.
  const publisherKey = toPublisherKey(publisher);
  if (!publisherKey || toPublisherKey(String(document.publisher ?? "")) !== publisherKey) return false;
  const wanted = new Set(author.split(",").map(toMatchKey).filter(Boolean));
  return (document.authors ?? []).some((name) => wanted.has(toMatchKey(String(name))));
}

function thumbnailOf(document) {
  try {
    const url = new URL(document.thumbnail);
    const isAllowed = url.protocol === "https:" && url.host === THUMBNAIL_HOST && !url.username && !url.password;
    return isAllowed ? url.href : null;
  } catch {
    return null;
  }
}

function contentsOf(document) {
  const contents = String(document.contents ?? "").trim();
  return contents ? contents.slice(0, CONTENTS_MAX_LENGTH) : null;
}

module.exports = { readQuery, hasIsbn, isSameBook, thumbnailOf, contentsOf };
