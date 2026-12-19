# librdxdelta.so: xdelta3 (VCDIFF) patch decoder for Retrodex, with LZMA.
# Sources are passed in by .github/workflows/emulators.yml:
#   -DXDELTA_DIR=<xdelta checkout>/xdelta3  -DXZ_DIR=<xz checkout>
cmake_minimum_required(VERSION 3.22)
project(rdxdelta C)

set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
set(XZ_NLS OFF CACHE BOOL "" FORCE)
set(XZ_TOOL_XZ OFF CACHE BOOL "" FORCE)
set(XZ_TOOL_XZDEC OFF CACHE BOOL "" FORCE)
set(XZ_TOOL_LZMADEC OFF CACHE BOOL "" FORCE)
set(XZ_TOOL_LZMAINFO OFF CACHE BOOL "" FORCE)
set(XZ_TOOL_SCRIPTS OFF CACHE BOOL "" FORCE)
set(XZ_TOOL_SYMLINKS OFF CACHE BOOL "" FORCE)
set(XZ_TOOL_SYMLINKS_LZMA OFF CACHE BOOL "" FORCE)
set(XZ_DOC OFF CACHE BOOL "" FORCE)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)
add_subdirectory(${XZ_DIR} xz EXCLUDE_FROM_ALL)

set(XD3_DEFS
  SIZEOF_SIZE_T=8 SIZEOF_UNSIGNED_INT=4 SIZEOF_UNSIGNED_LONG=8 SIZEOF_UNSIGNED_LONG_LONG=8
  XD3_USE_LARGEFILE64=1 XD3_POSIX=1 XD3_MAIN=0
  SECONDARY_DJW=1 SECONDARY_FGK=1 SECONDARY_LZMA=1 HAVE_LZMA_H=1)

if(ANDROID)
  add_library(rdxdelta SHARED rdx_xdelta.c ${XDELTA_DIR}/xdelta3.c)
  target_link_options(rdxdelta PRIVATE -Wl,-z,max-page-size=16384 -Wl,--gc-sections)
else()
  # Host test tool: rdx-apply <rom> <patch> <out>
  add_executable(rdx-apply rdx_xdelta.c ${XDELTA_DIR}/xdelta3.c test_main.c)
endif()
foreach(t rdxdelta rdx-apply)
  if(TARGET ${t})
    target_compile_definitions(${t} PRIVATE ${XD3_DEFS})
    target_include_directories(${t} PRIVATE ${XDELTA_DIR} ${XZ_DIR}/src/liblzma/api)
    target_compile_options(${t} PRIVATE -O2 -w)
    target_link_libraries(${t} PRIVATE liblzma)
  endif()
endforeach()
