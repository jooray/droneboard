// SPDX-License-Identifier: GPL-3.0-only
// Droneboard: structural check of a version 202 dictionary file before the v2 readers use it.

#ifndef LATINIME_VER2_DICT_VALIDATOR_H
#define LATINIME_VER2_DICT_VALIDATOR_H

#include "defines.h"
#include "utils/byte_array_view.h"

namespace latinime {

// The v2 readers (PatriciaTriePolicy, PatriciaTrieReadingUtils, the header and the bigram and
// shortcut list readers) read the mapped file through raw pointers and trust every length,
// offset and terminator in it. A dictionary can be imported from any file, so before a policy is
// built, isValid() walks the whole file once with bounds-checked reads and accepts it only when
// everything those readers follow stays inside the buffer:
//  - the header size and every header attribute string, with the key and value length limits;
//  - every PtNode array and PtNode: flags, code points (one-byte ones within the code point
//    table), probability, children position (strictly forward, so the trie has no cycles),
//    shortcut lists and bigram lists;
//  - no word is longer than MAX_WORD_LENGTH code points along any path from the root;
//  - every bigram target is the start of a PtNode, and no PtNode array is reached twice.
class Ver2DictValidator {
 public:
    // dictBuffer: the whole file, header included.
    static bool isValid(const ReadOnlyByteArrayView dictBuffer);

 private:
    DISALLOW_IMPLICIT_CONSTRUCTORS(Ver2DictValidator);
};

} // namespace latinime
#endif // LATINIME_VER2_DICT_VALIDATOR_H
