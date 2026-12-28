package com.project.inkling.data.backup

import android.content.ContentResolver

/**
 * 다른 앱의 제공자가 준 문서인지 본다. 이 앱의 제공자나 file 주소를 받으면 앱 안의 파일을 읽거나 덮어쓰게 된다.
 *
 * @param findOwner authority를 가진 앱의 패키지 이름을 찾는다. 보이지 않는 다른 앱이면 null이다.
 */
internal fun isForeignDocument(
    scheme: String?,
    authority: String?,
    ownPackage: String,
    findOwner: (authority: String) -> String?,
): Boolean {
    if (scheme != ContentResolver.SCHEME_CONTENT || authority.isNullOrEmpty()) return false
    // 시스템은 "0@authority"의 앞부분을 사용자 번호로 보고 뗀 뒤 제공자를 찾는다.
    return findOwner(authority.substringAfterLast('@')) != ownPackage
}
