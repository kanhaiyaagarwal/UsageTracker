package ai.kany.labs.usagetracker

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.ImageView
import androidx.cardview.widget.CardView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import com.bumptech.glide.request.RequestOptions
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import ai.kany.labs.usagetracker.network.models.ConversationMessage
import ai.kany.labs.usagetracker.network.models.MessageSender
import ai.kany.labs.usagetracker.network.models.MessageType
import java.text.SimpleDateFormat
import java.util.*

class ConversationMessagesAdapter : RecyclerView.Adapter<ConversationMessagesAdapter.MessageViewHolder>() {

    private var messages: List<ConversationMessage> = emptyList()

    fun updateMessages(newMessages: List<ConversationMessage>) {
        val diffCallback = MessageDiffCallback(messages, newMessages)
        val diffResult = DiffUtil.calculateDiff(diffCallback)

        messages = newMessages
        diffResult.dispatchUpdatesTo(this)
    }

    fun addMessage(message: ConversationMessage) {
        val newMessages = messages.toMutableList()
        newMessages.add(message)
        updateMessages(newMessages)
    }

    fun removeMessage(messageId: String) {
        val newMessages = messages.filterNot { it.id == messageId }
        updateMessages(newMessages)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MessageViewHolder {
        val layout = when (viewType) {
            MessageSender.USER.ordinal -> R.layout.item_message_user
            else -> R.layout.item_message_assistant
        }

        val view = LayoutInflater.from(parent.context).inflate(layout, parent, false)
        return MessageViewHolder(view)
    }

    override fun onBindViewHolder(holder: MessageViewHolder, position: Int) {
        holder.bind(messages[position])
    }

    override fun getItemCount(): Int = messages.size

    override fun getItemViewType(position: Int): Int {
        return messages[position].sender.ordinal
    }

    class MessageViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val messageText: TextView = itemView.findViewById(R.id.messageText)
        private val messageTime: TextView = itemView.findViewById(R.id.messageTime)
        private val messageInfo: TextView? = itemView.findViewById(R.id.messageInfo)
        private val extractedContentContainer: LinearLayout? = itemView.findViewById(R.id.extractedContentContainer)
        private val extractedContentText: TextView? = itemView.findViewById(R.id.extractedContentText)
        private val imageThumbnailContainer: CardView? = itemView.findViewById(R.id.imageThumbnailContainer)
        private val imageThumbnail: ImageView? = itemView.findViewById(R.id.imageThumbnail)

        fun bind(message: ConversationMessage) {
            messageText.text = message.content

            // Format timestamp
            val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
            messageTime.text = timeFormat.format(Date(message.timestamp))

            // Handle image thumbnails
            if (message.messageType == MessageType.IMAGE && (message.imagePath != null || message.imageUri != null)) {
                imageThumbnailContainer?.visibility = View.VISIBLE
                imageThumbnail?.let { imageView ->
                    val imageSource = message.imageUri ?: message.imagePath
                    if (!imageSource.isNullOrEmpty()) {
                        Glide.with(itemView.context)
                            .load(imageSource)
                            .apply(RequestOptions()
                                .transform(RoundedCorners(24))
                                .centerCrop())
                            .into(imageView)
                    }
                }
            } else {
                imageThumbnailContainer?.visibility = View.GONE
            }

            // Show message type info for special messages
            when (message.messageType) {
                MessageType.IMAGE -> {
                    messageInfo?.text = "📸 Image added"
                    messageInfo?.visibility = View.VISIBLE
                }
                MessageType.DOCUMENT -> {
                    messageInfo?.text = "📄 Document added"
                    messageInfo?.visibility = View.VISIBLE
                }
                else -> {
                    messageInfo?.visibility = View.GONE
                }
            }

            // Show extracted content for documents
            if (message.extractedContent != null && extractedContentContainer != null && extractedContentText != null) {
                val extractedInfo = buildString {
                    append("Extracted Information:\\n")
                    message.extractedContent.entities.forEach { (key, value) ->
                        append("• $key: $value\\n")
                    }
                }
                extractedContentText.text = extractedInfo
                extractedContentContainer.visibility = View.VISIBLE
            } else {
                extractedContentContainer?.visibility = View.GONE
            }

            // Visual indicator for delivery status
            if (!message.isDelivered) {
                messageText.alpha = 0.6f
                messageInfo?.text = "⚠️ Failed to send"
                messageInfo?.visibility = View.VISIBLE
            } else {
                messageText.alpha = 1.0f
            }

            // Processing indicator
            if (message.isProcessing) {
                messageInfo?.text = "⏳ Processing..."
                messageInfo?.visibility = View.VISIBLE
            }
        }
    }

    private class MessageDiffCallback(
        private val oldList: List<ConversationMessage>,
        private val newList: List<ConversationMessage>
    ) : DiffUtil.Callback() {

        override fun getOldListSize(): Int = oldList.size
        override fun getNewListSize(): Int = newList.size

        override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
            return oldList[oldItemPosition].id == newList[newItemPosition].id
        }

        override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
            return oldList[oldItemPosition] == newList[newItemPosition]
        }
    }
}