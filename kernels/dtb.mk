#
# SPDX-FileCopyrightText: The LineageOS Project
# SPDX-License-Identifier: Apache-2.0
#

MKDTIMG := $(HOST_OUT_EXECUTABLES)/mkdtimg$(HOST_EXECUTABLE_SUFFIX)

MTK_DTB_TREE := ../klee-modules/arch/$(KERNEL_ARCH)/boot/dts
MTK_DTB_BUILD_OUT := $(DTB_OUT)/build
MTK_DTB_OUT_DIR := $(MTK_DTB_BUILD_OUT)/$(MTK_DTB_TREE)

$(DTB_OUT):
	mkdir -p $(DTB_OUT)

$(INSTALLED_DTBIMAGE_TARGET): $(DTC) $(MKDTIMG) $(DTB_OUT) $(ALL_KERNEL_DEFCONFIG_SRCS)
	@echo "Building MTK dtb.img"
	$(hide) rm -rf $(MTK_DTB_OUT_DIR)
	$(hide) mkdir -p $(MTK_DTB_BUILD_OUT) $(dir $@)
	$(call make-kernel-config,$(MTK_DTB_BUILD_OUT),$(ALL_KERNEL_DEFCONFIG_SRCS))
	$(call internal-make-kernel-target,$(MTK_DTB_BUILD_OUT),dtstree=$(MTK_DTB_TREE) $(TARGET_KERNEL_DTB))
	@rm -f $@
	$(MKDTIMG) create $@ --page_size=2048 $(MTK_DTB_OUT_DIR)/$(TARGET_KERNEL_DTB)
	$(hide) touch -c $(DTB_OUT)
