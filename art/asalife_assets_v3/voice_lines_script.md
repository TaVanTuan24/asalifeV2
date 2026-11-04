# AsaLife — Kịch bản lời thoại của Asa (dùng cho TTS / thu âm sau này)

> Chưa có diễn viên lồng tiếng có license, nên bộ asset **không** chứa giọng người thật hay giọng giả.
> Trong app: giọng thật lấy từ tính năng **F6 Chat/TTS**. Khi TTS chưa sẵn sàng hoặc bị tắt, dùng âm "bíp" placeholder ở `audio/voice_*.ogg`.
> Biến: `{name}` = tên người dùng, `{coins}` = số xu, `{item}` = tên món đồ, `{quest}` = tên nhiệm vụ.
> Gợi ý giọng TTS: nữ trẻ, ấm, tốc độ 1.0–1.05, cao độ +2 semitone.

| ID | Ngữ cảnh | Tiếng Việt | English | SFX placeholder | Animation |
|---|---|---|---|---|---|
| alarm_01 | Báo thức buổi sáng | Chào buổi sáng, {name}! Dậy thôi nào, hôm nay mình cùng cố gắng nhé! | Good morning, {name}! Time to get up — let's do our best today! | voice_wakeup_greeting | wave |
| alarm_02 | Báo thức (lần 2 / snooze) | Ơ kìa, ngủ thêm 5 phút thôi đấy nhé… | Hey, just five more minutes, okay…? | voice_wakeup_greeting | blink → talking |
| alarm_03 | Dậy đúng giờ (+30 xu) | Giỏi quá! Cậu dậy đúng giờ rồi, tặng cậu 30 xu nè! | Amazing, you're up on time! Here are 30 coins! | voice_happy | celebrate |
| day_start | Bắt đầu ngày (+20 xu) | Mình cùng lên kế hoạch cho hôm nay nha! | Let's plan our day together! | voice_talk_chatter | talking |
| quest_01 | Hoàn thành nhiệm vụ | Xong rồi! "{quest}" đã hoàn thành, tuyệt vời! | Done! "{quest}" is complete — awesome! | voice_quest_complete | celebrate |
| quest_02 | Xong phiên tập trung 25 phút (+40 xu) | 25 phút tập trung trọn vẹn! Nghỉ một chút rồi mình làm tiếp nhé. | A full 25 minutes of focus! Take a short break, then let's continue. | voice_quest_complete | celebrate |
| quest_03 | Mục tiêu cá nhân (+50 xu) | Cậu làm được rồi! Mình tự hào về cậu lắm! | You did it! I'm so proud of you! | voice_happy | celebrate |
| quest_04 | Tổng kết ngày (+20 xu) | Hôm nay cậu đã cố gắng nhiều rồi. Ngủ ngon nhé! | You worked hard today. Sleep well! | voice_talk_chatter | talking |
| buy_01 | Mua đồ thành công | Cảm ơn nha! {item} đẹp quá, để mình đặt vào phòng liền! | Thank you! {item} is so cute — I'll put it in the room right away! | voice_purchase_thanks | celebrate |
| buy_02 | Không đủ xu | Hình như mình chưa đủ xu… làm thêm vài nhiệm vụ nhé! | Looks like we don't have enough coins yet… let's do a few more quests! | voice_talk_chatter | talking |
| buy_03 | Đeo phụ kiện (beret/kính) | Trông mình thế nào? Hợp không? | How do I look? Does it suit me? | voice_happy | wave |
| idle_01 | Nói chuyện vu vơ | Hôm nay trời đẹp ghê, cậu có muốn đi dạo không? | The weather's lovely today — want to go for a walk? | voice_talk_chatter | talking |
| idle_02 | Nói chuyện vu vơ | Nhớ uống nước nha! | Don't forget to drink some water! | voice_talk_chatter | talking |
| idle_03 | Nói chuyện vu vơ | Mình đang nghĩ nên trang trí phòng thêm gì đó… | I'm thinking about what to decorate the room with next… | voice_talk_chatter | idle |
| idle_04 | Bị chạm vào (tap) | Hihi, nhột quá! | Hehe, that tickles! | voice_happy | blink → celebrate |
| idle_05 | Lâu không mở app | Cậu quay lại rồi! Mình nhớ cậu lắm đó. | You're back! I missed you. | voice_happy | wave |
| night_01 | Buổi tối | Muộn rồi đó, đi ngủ sớm để mai dậy đúng giờ nhé. | It's getting late — sleep early so you can wake up on time tomorrow. | voice_talk_chatter | blink |

## Cách phát placeholder "bíp" (khi không có TTS)
- Mỗi ký tự/âm tiết hiển thị trong bong bóng chat → phát ngẫu nhiên 1 file `voice_blip_01..08` (60–90ms), pitch ngẫu nhiên ±5%, cách nhau ~60ms; dừng ở dấu câu.
- Câu vui / hoàn thành → `voice_happy` / `voice_quest_complete`; báo thức → `voice_wakeup_greeting`; mua đồ → `voice_purchase_thanks`.
- Đồng bộ miệng: frame `talking` 1/2/3 (A/E/O) theo nguyên âm của âm tiết, frame 0 khi im lặng.
