// SPDX-License-Identifier: GPL-3.0-only
#include "dictionary/structure/v2/ver2_dict_validator.h"

#include <cstdint>
#include <cstring>
#include <vector>

namespace latinime {

namespace {

// See HeaderReadWriteUtils, ByteArrayUtils, PatriciaTrieReadingUtils, BigramListReadWriteUtils
// and ShortcutListReadingUtils: these mirror their constants.
const int HEADER_SIZE_FIELD_POS = 8;     // magic (4), version (2), flags (2)
const int HEADER_OPTIONS_POS = 12;       // then header size (4)
const int MAX_ATTRIBUTE_KEY_LENGTH = 256;
const int MAX_ATTRIBUTE_VALUE_LENGTH = 2048;
const int CHARACTER_ARRAY_TERMINATOR = 0x1F;
const int MINIMUM_ONE_BYTE_CHARACTER_VALUE = 0x20;
const int MAX_UNICODE_CODE_POINT = 0x10FFFF;
const int NO_CODE_POINT_TABLE = -1;

const uint8_t FLAG_CHILDREN_POSITION_MASK = 0xC0;
const uint8_t FLAG_HAS_MULTIPLE_CHARS = 0x20;
const uint8_t FLAG_IS_TERMINAL = 0x10;
const uint8_t FLAG_HAS_SHORTCUT_TARGETS = 0x08;
const uint8_t FLAG_HAS_BIGRAMS = 0x04;

const uint8_t ATTRIBUTE_HAS_NEXT = 0x80;
const uint8_t BIGRAM_OFFSET_NEGATIVE = 0x40;
const uint8_t BIGRAM_ADDRESS_TYPE_MASK = 0x30;
const int SHORTCUT_LIST_SIZE_FIELD_SIZE = 2;

class Reader {
 public:
    Reader(const uint8_t *const data, const int size) : mData(data), mSize(size) {}

    int size() const { return mSize; }

    // Big-endian unsigned value of byteCount (1 to 4) bytes.
    bool readUint(const int byteCount, int *const pos, uint32_t *const out) const {
        if (*pos < 0 || *pos > mSize || byteCount > mSize - *pos) return false;
        uint32_t value = 0;
        for (int i = 0; i < byteCount; ++i) value = (value << 8) | mData[*pos + i];
        *pos += byteCount;
        *out = value;
        return true;
    }

    // One code point as ByteArrayUtils::readCodePointAndAdvancePosition reads it; -1 for the
    // terminator. A one-byte code point must have an entry in the code point table, if any.
    bool readCodePoint(const int codePointTableSize, int *const pos, int *const out) const {
        uint32_t first = 0;
        int p = *pos;
        if (!readUint(1, &p, &first)) return false;
        if (first < static_cast<uint32_t>(MINIMUM_ONE_BYTE_CHARACTER_VALUE)) {
            if (first == static_cast<uint32_t>(CHARACTER_ARRAY_TERMINATOR)) {
                *pos = p;
                *out = -1;
                return true;
            }
            uint32_t codePoint = 0;
            if (!readUint(3, pos, &codePoint)) return false;
            if (codePoint > static_cast<uint32_t>(MAX_UNICODE_CODE_POINT)) return false;
            *out = static_cast<int>(codePoint);
            return true;
        }
        if (codePointTableSize != NO_CODE_POINT_TABLE
                && static_cast<int>(first) - MINIMUM_ONE_BYTE_CHARACTER_VALUE
                        >= codePointTableSize) {
            return false;
        }
        *pos = p;
        *out = static_cast<int>(first);
        return true;
    }

    // A terminated string of at most maxLength code points, ending at or before end.
    bool readString(const int codePointTableSize, const int maxLength, const int end,
            int *const pos, int *const outLength, std::vector<int> *const outCodePoints) const {
        int length = 0;
        while (true) {
            int codePoint = 0;
            if (!readCodePoint(codePointTableSize, pos, &codePoint) || *pos > end) return false;
            if (codePoint < 0) break;
            if (++length > maxLength) return false;
            if (outCodePoints) outCodePoints->push_back(codePoint);
        }
        *outLength = length;
        return true;
    }

 private:
    const uint8_t *const mData;
    const int mSize;
};

bool attributeKeyIs(const std::vector<int> &key, const char *const name) {
    const size_t length = strlen(name);
    if (key.size() != length) return false;
    for (size_t i = 0; i < length; ++i) {
        if (key[i] != static_cast<unsigned char>(name[i])) return false;
    }
    return true;
}

// The header attributes, as HeaderReadWriteUtils::fetchAllHeaderAttributes reads them; returns
// the size of the code point table or NO_CODE_POINT_TABLE.
bool validateHeader(const Reader &file, const int headerSize, int *const outCodePointTableSize) {
    *outCodePointTableSize = NO_CODE_POINT_TABLE;
    int pos = HEADER_OPTIONS_POS;
    std::vector<int> key;
    while (pos < headerSize) {
        int length = 0;
        key.clear();
        if (!file.readString(NO_CODE_POINT_TABLE, MAX_ATTRIBUTE_KEY_LENGTH, headerSize, &pos,
                &length, &key)) {
            return false;
        }
        if (!file.readString(NO_CODE_POINT_TABLE, MAX_ATTRIBUTE_VALUE_LENGTH, headerSize, &pos,
                &length, nullptr)) {
            return false;
        }
        // the reader keeps the first value of a repeated key (std::map::insert), so must we
        if (*outCodePointTableSize == NO_CODE_POINT_TABLE && attributeKeyIs(key, "codePointTable")) {
            *outCodePointTableSize = length;
        }
    }
    return true;
}

bool validateShortcutList(const Reader &body, int *const pos) {
    const int listPos = *pos;
    uint32_t listSize = 0;
    if (!body.readUint(SHORTCUT_LIST_SIZE_FIELD_SIZE, pos, &listSize)) return false;
    if (listSize < static_cast<uint32_t>(SHORTCUT_LIST_SIZE_FIELD_SIZE)
            || static_cast<int>(listSize) > body.size() - listPos) {
        return false;
    }
    const int end = listPos + static_cast<int>(listSize);
    while (true) {
        uint32_t flags = 0;
        int length = 0;
        if (!body.readUint(1, pos, &flags) || *pos > end) return false;
        // a target may be longer than MAX_WORD_LENGTH (emoji sequences); the reader skips the rest
        if (!body.readString(NO_CODE_POINT_TABLE, end, end, pos, &length, nullptr)) return false;
        if ((flags & ATTRIBUTE_HAS_NEXT) == 0) break;
    }
    *pos = end;  // skipAllShortcuts() skips by the size field
    return true;
}

bool validateBigramList(const Reader &body, int *const pos, std::vector<int> *const targets) {
    while (true) {
        uint32_t flags = 0;
        if (!body.readUint(1, pos, &flags)) return false;
        const int addressSize = static_cast<int>((flags & BIGRAM_ADDRESS_TYPE_MASK) >> 4);
        if (addressSize == 0) return false;  // no target
        const int origin = *pos;
        uint32_t offset = 0;
        if (!body.readUint(addressSize, pos, &offset)) return false;
        const int64_t target = (flags & BIGRAM_OFFSET_NEGATIVE) != 0
                ? static_cast<int64_t>(origin) - offset : static_cast<int64_t>(origin) + offset;
        if (target < 0 || target >= body.size()) return false;
        targets->push_back(static_cast<int>(target));
        if ((flags & ATTRIBUTE_HAS_NEXT) == 0) break;
    }
    return true;
}

bool validateBody(const Reader &body, const int codePointTableSize) {
    if (body.size() <= 0) return false;
    std::vector<bool> arrayVisited(body.size(), false);
    std::vector<bool> ptNodeStart(body.size(), false);
    std::vector<int> bigramTargets;
    struct PtNodeArray { int pos; int depth; };
    std::vector<PtNodeArray> pending;
    pending.push_back({0 /* root */, 0});
    while (!pending.empty()) {
        const PtNodeArray array = pending.back();
        pending.pop_back();
        if (array.pos < 0 || array.pos >= body.size() || arrayVisited[array.pos]) return false;
        arrayVisited[array.pos] = true;
        int pos = array.pos;
        uint32_t first = 0, second = 0;
        if (!body.readUint(1, &pos, &first)) return false;
        uint32_t ptNodeCount = first;
        if (first >= 0x80) {
            if (!body.readUint(1, &pos, &second)) return false;
            ptNodeCount = ((first & 0x7F) << 8) ^ second;
        }
        for (uint32_t i = 0; i < ptNodeCount; ++i) {
            if (pos >= body.size()) return false;
            ptNodeStart[pos] = true;
            uint32_t flags = 0;
            if (!body.readUint(1, &pos, &flags)) return false;
            int charCount = 0;
            const int maxChars = MAX_WORD_LENGTH - array.depth;
            if ((flags & FLAG_HAS_MULTIPLE_CHARS) != 0) {
                if (!body.readString(codePointTableSize, maxChars, body.size(), &pos, &charCount,
                        nullptr) || charCount == 0) {
                    return false;
                }
            } else {
                int codePoint = 0;
                if (!body.readCodePoint(codePointTableSize, &pos, &codePoint) || codePoint < 0) {
                    return false;
                }
                charCount = 1;
            }
            if (charCount > maxChars) return false;
            uint32_t value = 0;
            if ((flags & FLAG_IS_TERMINAL) != 0 && !body.readUint(1, &pos, &value)) return false;
            const int childrenFieldSize = static_cast<int>((flags & FLAG_CHILDREN_POSITION_MASK) >> 6);
            if (childrenFieldSize > 0) {
                const int base = pos;
                if (!body.readUint(childrenFieldSize, &pos, &value)) return false;
                // children lie strictly after the field that points to them: no cycles
                if (value == 0 || static_cast<int64_t>(base) + value >= body.size()) return false;
                pending.push_back({base + static_cast<int>(value), array.depth + charCount});
            }
            if ((flags & FLAG_HAS_SHORTCUT_TARGETS) != 0 && !validateShortcutList(body, &pos)) {
                return false;
            }
            if ((flags & FLAG_HAS_BIGRAMS) != 0 && !validateBigramList(body, &pos, &bigramTargets)) {
                return false;
            }
        }
    }
    for (const int target : bigramTargets) {
        if (!ptNodeStart[target]) return false;
    }
    return true;
}

} // namespace

/* static */ bool Ver2DictValidator::isValid(const ReadOnlyByteArrayView dictBuffer) {
    if (dictBuffer.size() > static_cast<size_t>(INT32_MAX)) return false;
    const Reader file(dictBuffer.data(), static_cast<int>(dictBuffer.size()));
    int pos = HEADER_SIZE_FIELD_POS;
    uint32_t headerSize = 0;
    if (!file.readUint(4, &pos, &headerSize)) return false;
    if (headerSize < static_cast<uint32_t>(HEADER_OPTIONS_POS)
            || headerSize >= static_cast<uint32_t>(file.size())) {
        return false;
    }
    int codePointTableSize = NO_CODE_POINT_TABLE;
    if (!validateHeader(file, static_cast<int>(headerSize), &codePointTableSize)) return false;
    const Reader body(dictBuffer.data() + headerSize, file.size() - static_cast<int>(headerSize));
    return validateBody(body, codePointTableSize);
}

} // namespace latinime
