# SPDX-License-Identifier: GPL-3.0-only
# Host tests of the .kpd loader (kp_dictionary.cpp), built with AddressSanitizer and UBSan.
#   cmake -S native/droneswipe/tests -B build/kpd-test -DSWIPE_LIBRARY_DIR=<swipe-library checkout>
#   cmake --build build/kpd-test && build/kpd-test/kp_dictionary_test app/src/main/assets/swipe/en.kpd
# Only the swipe-library headers are needed (no ExecuTorch build); the checkout at the revision in
# tools/build-swipe-lib.sh is enough, e.g. build/swipe-native/swipe-library after that script ran.
cmake_minimum_required(VERSION 3.17)
project(kp_dictionary_test LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
if(NOT CMAKE_BUILD_TYPE)
    set(CMAKE_BUILD_TYPE RelWithDebInfo)
endif()
if(NOT SWIPE_LIBRARY_DIR)
    message(FATAL_ERROR "Set -DSWIPE_LIBRARY_DIR=<path to a FUTO swipe-library checkout>")
endif()

add_executable(kp_dictionary_test kp_dictionary_test.cpp ${SWIPE_LIBRARY_DIR}/src/unicode_case.cpp)
target_include_directories(kp_dictionary_test PRIVATE .. ${SWIPE_LIBRARY_DIR}/include)
target_compile_options(kp_dictionary_test PRIVATE -fsanitize=address,undefined -fno-sanitize-recover=all -fno-omit-frame-pointer)
target_link_options(kp_dictionary_test PRIVATE -fsanitize=address,undefined)
