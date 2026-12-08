package com.devking.cricmvp.ui.cards

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.devking.cricmvp.R
import com.devking.cricmvp.databinding.ItemCardPageBinding

/**
 * One page per card for the ViewPager2. (ViewPager2 is a RecyclerView inside, so it takes a normal
 * RecyclerView adapter.)
 *
 * Each page shows the card as the RENDERED image, not as live views: what you see is exactly the
 * picture that gets shared. Pages are drawn at half size (540 x 675) to keep memory low; the full
 * 1080 x 1350 image is only made when you tap Share.
 */
class PlayerCardAdapter : ListAdapter<PlayerCardData, PlayerCardAdapter.Holder>(Diff) {

    class Holder(val binding: ItemCardPageBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemCardPageBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val data = getItem(position)
        val image = holder.binding.cardImage
        image.setImageBitmap(CardRenderer.render(image.context, data, scale = PREVIEW_SCALE))
        // The image has no text a screen reader can read, so describe it.
        image.contentDescription = image.context.getString(
            R.string.a11y_card, data.name, data.teamName, data.headline, data.points,
        )
    }

    override fun onViewRecycled(holder: Holder) {
        holder.binding.cardImage.setImageDrawable(null) // let the old bitmap be garbage collected
    }

    private object Diff : DiffUtil.ItemCallback<PlayerCardData>() {
        override fun areItemsTheSame(old: PlayerCardData, new: PlayerCardData) = old.playerId == new.playerId
        override fun areContentsTheSame(old: PlayerCardData, new: PlayerCardData) = old == new
    }

    private companion object {
        const val PREVIEW_SCALE = 0.5f
    }
}
