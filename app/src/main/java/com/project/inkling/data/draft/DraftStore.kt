package com.project.inkling.data.draft

/** 작성 중인 내용의 저장소. 읽거나 쓰지 못해도 예외를 던지지 않아 화면은 계속 동작한다. */
interface DraftStore {
    // 쓰는 화면 하나를 연다. 같은 key를 여러 화면이 열면 내용이 있는 화면 가운데 가장 나중에 연 것만 저장한다.
    fun <T : Draft> open(key: DraftKey<T>): DraftSession<T>

    // 남아 있는 내용을 읽는다. 쓰고 있는 화면이 있거나, 30일이 지났거나, 손상됐으면 null이다.
    suspend fun <T : Draft> read(key: DraftKey<T>): T?

    // 남아 있는 내용을 지운다. 쓰고 있는 화면이 있으면 그대로 둔다.
    suspend fun delete(key: DraftKey<*>)

    // 30일이 지났거나 책이 지워진 내용을 정리한다. 쓰고 있는 화면의 내용은 그대로 둔다.
    suspend fun cleanUp(isBookMissing: suspend (bookId: String) -> Boolean)

    // 모두 지운다. 열려 있던 화면은 그 뒤로 저장하지 못한다. 지우지 못했으면 false다.
    suspend fun clearAll(): Boolean
}

/** 쓰는 화면 하나. [discard]나 [release] 뒤에는 아무것도 저장하지 않는다. */
interface DraftSession<T : Draft> {
    // 이 화면을 열기 전에 남은 내용. 같은 내용을 쓰는 다른 화면이 있으면 그 화면의 것이라 null이다.
    // [isOwn]은 다시 만들어진 화면이 넘긴다. 자기가 쓴 내용만 받고, 다른 화면의 것은 지우지도 않는다.
    // 화면과 다른 스레드에서 부를 수 있다.
    suspend fun read(isOwn: ((T) -> Boolean)? = null): T?

    // 내용을 저장한다. null이면 이 화면이 읽었거나 쓴 내용을 지운다. 아래 화면의 내용은 남긴다.
    // 바로 돌아오고, 부른 순서대로 처리한다.
    fun save(draft: T?)

    // 저장했거나 버린 내용을 지우고 끝낸다. [release] 뒤에 불러도 이 화면이 쓴 내용은 지운다.
    fun discard()

    // 내용을 남긴 채 끝낸다.
    fun release()
}
