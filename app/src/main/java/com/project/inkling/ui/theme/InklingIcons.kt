package com.project.inkling.ui.theme

import androidx.annotation.DrawableRes
import com.project.inkling.R

/**
 * Figma "아이콘 모음"의 아이콘. `Icon(painterResource(InklingIcons.Home), contentDescription)`처럼 쓴다.
 *
 * 단색 아이콘은 `Icon`의 `tint`로 색을 정한다. [Quote]의 원래 색(#8E9BB8)을 쓰려면
 * `tint = InklingTheme.colors.text.disabled`를 넘긴다.
 *
 * [StarFilled], [StarEmpty], [StarHalf], [Logo]는 리소스에 색이 들어 있어 `tint = Color.Unspecified`로 쓴다.
 * [Logo]는 한 가지 색이라 네이비 배경 위에서는 `tint = InklingTheme.colors.text.inverse`(흰색)를 줄 수 있다.
 * 별은 rating.on(#1F2A44)·rating.off(#8E9BB8)이고, [StarHalf]는 두 색을 함께 써서 단색 tint를 주면 반이 사라진다.
 */
object InklingIcons {
    @DrawableRes val Home = R.drawable.ic_home
    @DrawableRes val Camera = R.drawable.ic_camera
    @DrawableRes val Books = R.drawable.ic_books
    @DrawableRes val Search = R.drawable.ic_search
    @DrawableRes val Pen = R.drawable.ic_pen
    @DrawableRes val Eraser = R.drawable.ic_eraser
    @DrawableRes val Undo = R.drawable.ic_undo
    @DrawableRes val Back = R.drawable.ic_back
    @DrawableRes val Forward = R.drawable.ic_forward
    @DrawableRes val Down = R.drawable.ic_down
    @DrawableRes val Up = R.drawable.ic_up
    @DrawableRes val Close = R.drawable.ic_close
    @DrawableRes val Plus = R.drawable.ic_plus
    @DrawableRes val Check = R.drawable.ic_check
    @DrawableRes val More = R.drawable.ic_more
    @DrawableRes val Refresh = R.drawable.ic_refresh
    @DrawableRes val Share = R.drawable.ic_share
    @DrawableRes val User = R.drawable.ic_user
    @DrawableRes val Flash = R.drawable.ic_flash
    @DrawableRes val Image = R.drawable.ic_image
    @DrawableRes val Trash = R.drawable.ic_trash
    @DrawableRes val Copy = R.drawable.ic_copy
    @DrawableRes val Download = R.drawable.ic_download
    @DrawableRes val Calendar = R.drawable.ic_calendar
    @DrawableRes val Bell = R.drawable.ic_bell
    @DrawableRes val Info = R.drawable.ic_info
    @DrawableRes val Swap = R.drawable.ic_swap
    @DrawableRes val Bookmark = R.drawable.ic_bookmark
    @DrawableRes val Quote = R.drawable.ic_quote
    @DrawableRes val Clock = R.drawable.ic_clock
    @DrawableRes val Document = R.drawable.ic_document
    @DrawableRes val Lock = R.drawable.ic_lock
    @DrawableRes val Logout = R.drawable.ic_logout

    @DrawableRes val StarFilled = R.drawable.ic_star_filled
    @DrawableRes val StarEmpty = R.drawable.ic_star_empty
    @DrawableRes val StarHalf = R.drawable.ic_star_half
    @DrawableRes val Logo = R.drawable.ic_logo
}
