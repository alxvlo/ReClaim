<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="title" value="${empty account ? 'New account' : 'Edit account'}"/>
<%@ include file="../includes/header.jsp" %>
<div class="row justify-content-center">
    <div class="col-md-6">
        <h1 class="h3 mb-3"><c:out value="${title}"/></h1>
        <form method="post" action="${ctx}/admin/accounts/${empty account ? 'new' : 'edit'}" class="card card-body">
            <input type="hidden" name="_csrf" value="${sessionScope.csrf}">
            <c:if test="${not empty account}"><input type="hidden" name="id" value="${account.id}"></c:if>
            <c:set var="fFirst" value="${not empty form ? form.firstName : account.firstName}"/>
            <c:set var="fLast" value="${not empty form ? form.lastName : account.lastName}"/>
            <c:set var="fRole" value="${not empty param.role ? param.role : account.role}"/>
            <div class="mb-3">
                <label for="email" class="form-label">Email</label>
                <c:choose>
                    <c:when test="${empty account}">
                        <input type="email" class="form-control" id="email" name="email" maxlength="120" value="<c:out value='${form.email}'/>" required autofocus>
                    </c:when>
                    <c:otherwise><input type="text" class="form-control" id="email" value="<c:out value='${account.email}'/>" disabled></c:otherwise>
                </c:choose>
            </div>
            <div class="row">
                <div class="col-md-6 mb-3">
                    <label for="firstName" class="form-label">First name</label>
                    <input type="text" class="form-control" id="firstName" name="firstName" maxlength="60" value="<c:out value='${fFirst}'/>" required>
                </div>
                <div class="col-md-6 mb-3">
                    <label for="lastName" class="form-label">Last name</label>
                    <input type="text" class="form-control" id="lastName" name="lastName" maxlength="60" value="<c:out value='${fLast}'/>" required>
                </div>
            </div>
            <div class="mb-3">
                <label for="role" class="form-label">Role</label>
                <select class="form-select" id="role" name="role">
                    <c:forEach var="r" items="${roles}"><option value="${r}" ${r == fRole ? 'selected' : ''}>${r}</option></c:forEach>
                </select>
            </div>
            <c:if test="${empty account}">
                <div class="mb-3">
                    <label for="password" class="form-label">Temporary password</label>
                    <input type="password" class="form-control" id="password" name="password" minlength="8" required>
                    <div class="form-text">At least 8 characters. Tell the user to keep it private.</div>
                </div>
            </c:if>
            <button type="submit" class="btn btn-primary">${empty account ? 'Create account' : 'Save changes'}</button>
        </form>
    </div>
</div>
<%@ include file="../includes/footer.jsp" %>
